package com.example.furikomi.service;

import com.example.furikomi.common.AuditAction;
import com.example.furikomi.common.AuditLogger;
import com.example.furikomi.common.BusinessException;
import com.example.furikomi.common.BusinessException.Violation;
import com.example.furikomi.common.Masking;
import com.example.furikomi.common.MessageId;
import com.example.furikomi.common.Operator;
import com.example.furikomi.common.SystemClock;
import com.example.furikomi.domain.Account;
import com.example.furikomi.domain.Bank;
import com.example.furikomi.domain.Branch;
import com.example.furikomi.domain.FeeCategory;
import com.example.furikomi.domain.TransferReservation;
import com.example.furikomi.domain.TransferStatus;
import com.example.furikomi.repository.AccountRepository;
import com.example.furikomi.repository.BankRepository;
import com.example.furikomi.repository.TransferReservationRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.example.furikomi.service.TransferInputValidator.F_ACCOUNT_NUMBER;
import static com.example.furikomi.service.TransferInputValidator.F_BANK;
import static com.example.furikomi.service.TransferInputValidator.F_BRANCH;
import static com.example.furikomi.service.TransferInputValidator.F_FROM_ACCOUNT;

/**
 * 振込予約の登録（SPEC 3章 1〜4、5章）。
 */
@Stateless
public class TransferRegistrationService {

    /** 確認画面に出す内容。 */
    public record Preview(TransferInput input, String fromDisplay, String fromHolderName, long fromBalance,
                          String toBankName, String toBranchName, FeeCategory feeCategory, long fee, long total,
                          boolean approvalRequired, boolean balanceWarning) implements Serializable {
    }

    public record Result(long reservationId, TransferStatus status) implements Serializable {
    }

    @Inject
    TransferInputValidator validator;
    @Inject
    AccountRepository accountRepository;
    @Inject
    BankRepository bankRepository;
    @Inject
    TransferReservationRepository reservationRepository;
    @Inject
    FeeCalculator feeCalculator;
    @Inject
    SettingService settingService;
    @Inject
    AuditLogger auditLogger;
    @Inject
    SystemClock clock;

    public TransferRegistrationService() {
    }

    /** テスト用。 */
    public TransferRegistrationService(TransferInputValidator validator, AccountRepository accountRepository,
                                       BankRepository bankRepository, TransferReservationRepository reservationRepository,
                                       FeeCalculator feeCalculator, SettingService settingService,
                                       AuditLogger auditLogger, SystemClock clock) {
        this.validator = validator;
        this.accountRepository = accountRepository;
        this.bankRepository = bankRepository;
        this.reservationRepository = reservationRepository;
        this.feeCalculator = feeCalculator;
        this.settingService = settingService;
        this.auditLogger = auditLogger;
        this.clock = clock;
    }

    /**
     * 全チェックを行い、手数料を計算して確認内容を返す。違反があれば全件を {@link BusinessException} で返す。
     */
    public Preview validate(TransferInput in) {
        LocalDate today = clock.today();
        List<Violation> violations = new ArrayList<>(validator.validate(in, today));

        Account from = null;
        if (in.fromAccountId() != null) {
            from = accountRepository.find(in.fromAccountId()).orElse(null);
            if (from == null) {
                violations.add(new Violation(F_FROM_ACCOUNT, MessageId.ACCOUNT_NOT_FOUND));
            } else if (!from.isActive()) {
                violations.add(new Violation(F_FROM_ACCOUNT, MessageId.FROM_ACCOUNT_NOT_ACTIVE));
            }
        }

        Bank bank = null;
        Branch branch = null;
        if (noViolation(violations, F_BANK)) {
            bank = bankRepository.find(in.toBankCode()).orElse(null);
            if (bank == null) {
                violations.add(new Violation(F_BANK, MessageId.BANK_NOT_FOUND));
            }
        }
        if (bank != null && noViolation(violations, F_BRANCH)) {
            branch = bankRepository.findBranch(in.toBankCode(), in.toBranchCode()).orElse(null);
            if (branch == null) {
                violations.add(new Violation(F_BRANCH, MessageId.BRANCH_NOT_FOUND));
            }
        }

        // 自行宛て: 振込先口座の実在・有効と、振込元との同一口座をチェック（SPEC 5.4）
        if (bank != null && bank.isOwnBank() && branch != null && in.toAccountType() != null
                && noViolation(violations, F_ACCOUNT_NUMBER)) {
            Optional<Account> to = accountRepository.findByNumber(in.toBranchCode(), in.toAccountType(),
                    in.toAccountNumber());
            if (to.isEmpty() || !to.get().isActive()) {
                violations.add(new Violation(F_ACCOUNT_NUMBER, MessageId.TO_ACCOUNT_NOT_FOUND));
            } else if (from != null && to.get().getAccountId().equals(from.getAccountId())) {
                violations.add(new Violation(F_ACCOUNT_NUMBER, MessageId.SAME_ACCOUNT));
            }
        }

        if (!violations.isEmpty()) {
            throw new BusinessException(violations);
        }

        FeeCategory category = feeCalculator.categorize(from.getBranchCode(), bank, in.toBranchCode());
        long fee = feeCalculator.calculate(category, in.amount(), today);
        long total = in.amount() + fee;
        boolean approvalRequired = in.amount() >= settingService.approvalThreshold();
        boolean balanceWarning = from.getBalance() < total;
        return new Preview(in, from.displayNumber(), from.getHolderNameKana(), from.getBalance(), bank.getBankName(),
                branch.getBranchName(), category, fee, total, approvalRequired, balanceWarning);
    }

    /**
     * 予約を登録する。登録（REGISTERED）と承認要否判定（APPROVED / PENDING_APPROVAL）を同じトランザクションで行う。
     */
    public Result register(TransferInput in, Operator operator) {
        Preview p = validate(in);
        Account from = accountRepository.find(in.fromAccountId()).orElseThrow();
        TransferReservation r = TransferReservation.register(from, in.toBankCode(), in.toBranchCode(),
                in.toAccountType(), in.toAccountNumber(), in.toHolderName(), in.amount(), p.fee(),
                in.scheduledDate(), blankToNull(in.memo()), operator.userId(), clock.now());
        reservationRepository.persist(r);
        reservationRepository.flush();
        String id = String.valueOf(r.getReservationId());
        auditLogger.record(operator.userId(), AuditAction.TRANSFER_REGISTER, id, AuditLogger.detail(
                "fromStatus", null, "toStatus", r.getStatus().name(),
                "amount", r.getAmount(), "fee", r.getFee(),
                "fromAccount", Masking.accountNumber(from.getAccountNumber()),
                "toBank", r.getToBankCode(), "toAccount", Masking.accountNumber(r.getToAccountNumber()),
                "scheduledDate", r.getScheduledDate().toString()));

        TransferStatus before = r.getStatus();
        r.decideApproval(p.approvalRequired());
        auditLogger.record(Operator.SYSTEM.userId(), AuditAction.TRANSFER_APPROVAL_CHECK, id, AuditLogger.detail(
                "fromStatus", before.name(), "toStatus", r.getStatus().name()));
        return new Result(r.getReservationId(), r.getStatus());
    }

    private static boolean noViolation(List<Violation> violations, String field) {
        return violations.stream().noneMatch(v -> field.equals(v.field()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
