package com.example.furikomi.service;

import com.example.furikomi.common.AuditAction;
import com.example.furikomi.common.AuditLogger;
import com.example.furikomi.common.Exceptions;
import com.example.furikomi.common.Masking;
import com.example.furikomi.common.Operator;
import com.example.furikomi.common.SystemClock;
import com.example.furikomi.domain.Account;
import com.example.furikomi.domain.Bank;
import com.example.furikomi.domain.FailureCode;
import com.example.furikomi.domain.TransactionDirection;
import com.example.furikomi.domain.TransactionHistory;
import com.example.furikomi.domain.TransferReservation;
import com.example.furikomi.domain.TransferStatus;
import com.example.furikomi.repository.AccountRepository;
import com.example.furikomi.repository.BankRepository;
import com.example.furikomi.repository.TransactionHistoryRepository;
import com.example.furikomi.repository.TransferReservationRepository;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * 振込の実行（SPEC 3章 6、5.5、9章）。夜間バッチから呼ばれる。
 * 1 件ごとに独立したトランザクションで実行し、楽観ロックの競合時は再試行する（DECISIONS.md D32）。
 */
@Stateless
public class TransferExecutionService {

    private static final Logger LOG = Logger.getLogger(TransferExecutionService.class.getName());

    /** 競合時の再試行回数（初回を含まない）。 */
    public static final int MAX_RETRIES = 3;

    static final String DESC_TRANSFER = "フリコミ ";
    static final String DESC_FEE = "フリコミテスウリョウ";

    public enum Outcome { EXECUTED, FAILED, SKIPPED }

    public record Result(long reservationId, Outcome outcome, FailureCode failureCode) {
    }

    @Inject
    TransferReservationRepository reservationRepository;
    @Inject
    AccountRepository accountRepository;
    @Inject
    BankRepository bankRepository;
    @Inject
    TransactionHistoryRepository historyRepository;
    @Inject
    AuditLogger auditLogger;
    @Inject
    SystemClock clock;
    @Inject
    TransactionRunner runner;

    public TransferExecutionService() {
    }

    /** テスト用。 */
    public TransferExecutionService(TransferReservationRepository reservationRepository,
                                    AccountRepository accountRepository, BankRepository bankRepository,
                                    TransactionHistoryRepository historyRepository, AuditLogger auditLogger,
                                    SystemClock clock, TransactionRunner runner) {
        this.reservationRepository = reservationRepository;
        this.accountRepository = accountRepository;
        this.bankRepository = bankRepository;
        this.historyRepository = historyRepository;
        this.auditLogger = auditLogger;
        this.clock = clock;
        this.runner = runner;
    }

    /** 実行予定日が処理日以前の承認待ちを「承認期限切れ」で取り消す。取り消した件数を返す。 */
    public int expirePending(LocalDate processDate) {
        List<TransferReservation> expired = reservationRepository.findExpiredPending(processDate);
        for (TransferReservation r : expired) {
            TransferStatus before = r.getStatus();
            r.expire();
            auditLogger.record(Operator.SYSTEM.userId(), AuditAction.TRANSFER_EXPIRE,
                    String.valueOf(r.getReservationId()), AuditLogger.detail("fromStatus", before.name(),
                            "toStatus", r.getStatus().name(), "reason", FailureCode.APPROVAL_EXPIRED.label(),
                            "processDate", processDate.toString()));
        }
        return expired.size();
    }

    /** 処理日に実行する予約の ID（予約ID の昇順）。 */
    public List<Long> findExecutableIds(LocalDate processDate) {
        return reservationRepository.findExecutableIds(processDate);
    }

    /**
     * 1 件を実行する。トランザクションは 1 回の試行ごとに新しく張る。
     * 承認済でない・処理日が違う予約は何もしない（再実行しても二重に実行しない）。
     */
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public Result execute(long reservationId, LocalDate processDate) {
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                return runner.requiresNew(() -> executeOnce(reservationId, processDate));
            } catch (RuntimeException e) {
                if (!Exceptions.isOptimisticLockFailure(e)) {
                    throw e;
                }
                int tried = attempt + 1;
                LOG.info(() -> "更新が競合したため再試行します: 予約ID=" + reservationId + " 試行=" + tried);
            }
        }
        return runner.requiresNew(() -> failWithConflict(reservationId));
    }

    Result executeOnce(long reservationId, LocalDate processDate) {
        Optional<TransferReservation> found = reservationRepository.findForUpdate(reservationId);
        if (found.isEmpty() || found.get().getStatus() != TransferStatus.APPROVED
                || !found.get().getScheduledDate().equals(processDate)) {
            return new Result(reservationId, Outcome.SKIPPED, null);
        }
        TransferReservation r = found.get();
        Account from = r.getFromAccount();
        OffsetDateTime now = clock.now();

        if (!from.isActive()) {
            return fail(r, FailureCode.FROM_ACCOUNT_CLOSED, now);
        }
        Account to = null;
        if (isOwnBank(r.getToBankCode())) {
            to = accountRepository.findByNumber(r.getToBranchCode(), r.getToAccountType(), r.getToAccountNumber())
                    .filter(Account::isActive).orElse(null);
            if (to == null) {
                return fail(r, FailureCode.TO_ACCOUNT_INVALID, now);
            }
        }
        if (from.getBalance() < r.totalWithdrawal()) {
            return fail(r, FailureCode.INSUFFICIENT_BALANCE, now);
        }

        Long rid = r.getReservationId();
        from.withdraw(r.getAmount());
        historyRepository.persist(new TransactionHistory(from, now, TransactionDirection.WITHDRAWAL, r.getAmount(),
                from.getBalance(), DESC_TRANSFER + r.getToHolderName(), rid));
        if (r.getFee() > 0) {
            from.withdraw(r.getFee());
            historyRepository.persist(new TransactionHistory(from, now, TransactionDirection.WITHDRAWAL, r.getFee(),
                    from.getBalance(), DESC_FEE, rid));
        }
        if (to != null) {
            to.deposit(r.getAmount());
            historyRepository.persist(new TransactionHistory(to, now, TransactionDirection.DEPOSIT, r.getAmount(),
                    to.getBalance(), DESC_TRANSFER + from.getHolderNameKana(), rid));
        }
        r.markExecuted(now);
        auditLogger.record(Operator.SYSTEM.userId(), AuditAction.TRANSFER_EXECUTE, String.valueOf(rid),
                AuditLogger.detail("fromStatus", TransferStatus.APPROVED.name(), "toStatus", r.getStatus().name(),
                        "fromAccount", Masking.accountNumber(from.getAccountNumber()),
                        "amount", r.getAmount(), "fee", r.getFee(), "ownBank", to != null));
        // 楽観ロックの競合をここで検出する（コミット時ではなく、再試行できる形の例外にする）
        reservationRepository.flush();
        return new Result(rid, Outcome.EXECUTED, null);
    }

    private Result fail(TransferReservation r, FailureCode code, OffsetDateTime now) {
        r.markFailed(code, now);
        auditLogger.record(Operator.SYSTEM.userId(), AuditAction.TRANSFER_EXECUTE_FAILED,
                String.valueOf(r.getReservationId()), AuditLogger.detail("fromStatus", TransferStatus.APPROVED.name(),
                        "toStatus", r.getStatus().name(), "failureCode", code.name()));
        reservationRepository.flush();
        LOG.info(() -> "振込を実行できませんでした: 予約ID=" + r.getReservationId() + " 理由=" + code);
        return new Result(r.getReservationId(), Outcome.FAILED, code);
    }

    private Result failWithConflict(long reservationId) {
        Optional<TransferReservation> found = reservationRepository.findForUpdate(reservationId);
        if (found.isEmpty() || found.get().getStatus() != TransferStatus.APPROVED) {
            return new Result(reservationId, Outcome.SKIPPED, null);
        }
        return fail(found.get(), FailureCode.CONFLICT, clock.now());
    }

    private boolean isOwnBank(String bankCode) {
        return bankRepository.find(bankCode).map(Bank::isOwnBank).orElse(false);
    }
}
