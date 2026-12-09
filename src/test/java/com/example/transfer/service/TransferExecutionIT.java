package com.example.transfer.service;

import com.example.transfer.common.AuditLogger;
import com.example.transfer.common.SystemClock;
import com.example.transfer.domain.Account;
import com.example.transfer.domain.AccountStatus;
import com.example.transfer.domain.FailureCode;
import com.example.transfer.domain.TransactionDirection;
import com.example.transfer.domain.TransactionHistory;
import com.example.transfer.domain.TransferStatus;
import com.example.transfer.repository.AccountRepository;
import com.example.transfer.repository.AuditLogRepository;
import com.example.transfer.repository.BankRepository;
import com.example.transfer.repository.TransactionHistoryRepository;
import com.example.transfer.repository.TransferReservationRepository;
import com.example.transfer.service.TransferExecutionService.Outcome;
import com.example.transfer.service.TransferExecutionService.Result;
import com.example.transfer.testsupport.PostgresTestSupport;
import com.example.transfer.testsupport.SeTransactionRunner;
import com.example.transfer.testsupport.TestData;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 夜間実行の結合テスト（PostgreSQL）。SPEC 14章の受入基準:
 * 残高不足で FAILED、自行宛てで双方の口座に明細、他行宛てで出金のみ、再実行で二重実行しない、並行実行で残高がマイナスにならない。
 */
class TransferExecutionIT {

    /** 2027-03-01（月）は営業日。 */
    private static final LocalDate PROCESS_DATE = LocalDate.of(2027, 3, 1);
    private static EntityManagerFactory emf;
    private EntityManager em;

    @BeforeAll
    static void startDb() {
        emf = PostgresTestSupport.emf();
    }

    @BeforeEach
    void open() {
        em = emf.createEntityManager();
    }

    @AfterEach
    void close() {
        em.close();
    }

    static TransferExecutionService service(EntityManager em) {
        SystemClock clock = new SystemClock(Clock.fixed(
                OffsetDateTime.parse("2027-03-01T22:00:05+09:00").toInstant(), SystemClock.ZONE));
        return new TransferExecutionService(new TransferReservationRepository(em), new AccountRepository(em),
                new BankRepository(em), new TransactionHistoryRepository(em),
                new AuditLogger(new AuditLogRepository(em), clock), clock, new SeTransactionRunner(em));
    }

    private List<TransactionHistory> histories(long reservationId) {
        em.clear();
        return new TransactionHistoryRepository(em).findByReservation(reservationId);
    }

    @Test
    void 自行宛ては振込元から金額と手数料を出金し振込先に入金する() {
        long from = TestData.account(em, "001", 100_000, AccountStatus.ACTIVE);
        long to = TestData.account(em, "002", 5_000, AccountStatus.ACTIVE);
        String toNumber = TestData.findAccount(em, to).getAccountNumber();
        long id = TestData.reservation(em, from, "9101", "002", toNumber, 30_000, 220, PROCESS_DATE, false);

        Result result = service(em).execute(id, PROCESS_DATE);

        assertThat(result.outcome()).isEqualTo(Outcome.EXECUTED);
        assertThat(TestData.findAccount(em, from).getBalance()).isEqualTo(100_000 - 30_000 - 220);
        assertThat(TestData.findAccount(em, to).getBalance()).isEqualTo(5_000 + 30_000);
        assertThat(TestData.findReservation(em, id).getStatus()).isEqualTo(TransferStatus.EXECUTED);
        List<TransactionHistory> rows = histories(id);
        assertThat(rows).extracting(TransactionHistory::getDirection, TransactionHistory::getAmount,
                        TransactionHistory::getBalanceAfter)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(TransactionDirection.WITHDRAWAL, 30_000L, 70_000L),
                        org.assertj.core.groups.Tuple.tuple(TransactionDirection.WITHDRAWAL, 220L, 69_780L),
                        org.assertj.core.groups.Tuple.tuple(TransactionDirection.DEPOSIT, 30_000L, 35_000L));
        assertThat(rows.get(2).getAccount().getAccountId()).isEqualTo(to);
        assertThat(rows.get(0).getDescription()).isEqualTo("フリコミ シケン　ハナコ");
    }

    @Test
    void 他行宛ては出金のみ() {
        long from = TestData.account(em, "001", 100_000, AccountStatus.ACTIVE);
        long id = TestData.reservation(em, from, "9102", "210", "7654321", 50_000, 550, PROCESS_DATE, false);

        assertThat(service(em).execute(id, PROCESS_DATE).outcome()).isEqualTo(Outcome.EXECUTED);
        assertThat(TestData.findAccount(em, from).getBalance()).isEqualTo(100_000 - 50_550);
        assertThat(histories(id)).allMatch(h -> h.getDirection() == TransactionDirection.WITHDRAWAL).hasSize(2);
    }

    @Test
    void 残高不足は実行エラーで残高は変わらない() {
        long from = TestData.account(em, "001", 50_549, AccountStatus.ACTIVE);
        long id = TestData.reservation(em, from, "9102", "210", "7654321", 50_000, 550, PROCESS_DATE, false);

        Result result = service(em).execute(id, PROCESS_DATE);

        assertThat(result.outcome()).isEqualTo(Outcome.FAILED);
        assertThat(result.failureCode()).isEqualTo(FailureCode.INSUFFICIENT_BALANCE);
        assertThat(TestData.findReservation(em, id).getStatus()).isEqualTo(TransferStatus.FAILED);
        assertThat(TestData.findAccount(em, from).getBalance()).isEqualTo(50_549);
        assertThat(histories(id)).isEmpty();
    }

    @Test
    void 残高ちょうどなら実行できる() {
        long from = TestData.account(em, "001", 50_550, AccountStatus.ACTIVE);
        long id = TestData.reservation(em, from, "9102", "210", "7654321", 50_000, 550, PROCESS_DATE, false);
        assertThat(service(em).execute(id, PROCESS_DATE).outcome()).isEqualTo(Outcome.EXECUTED);
        assertThat(TestData.findAccount(em, from).getBalance()).isZero();
    }

    @Test
    void 振込先口座が解約済みなら実行エラー() {
        long from = TestData.account(em, "001", 100_000, AccountStatus.ACTIVE);
        long to = TestData.account(em, "001", 0, AccountStatus.CLOSED);
        String toNumber = TestData.findAccount(em, to).getAccountNumber();
        long id = TestData.reservation(em, from, "9101", "001", toNumber, 1_000, 0, PROCESS_DATE, false);

        Result result = service(em).execute(id, PROCESS_DATE);
        assertThat(result.failureCode()).isEqualTo(FailureCode.TO_ACCOUNT_INVALID);
        assertThat(TestData.findAccount(em, from).getBalance()).isEqualTo(100_000);
    }

    @Test
    void 同じ処理日で再実行しても二重に実行しない() {
        long from = TestData.account(em, "001", 100_000, AccountStatus.ACTIVE);
        long id = TestData.reservation(em, from, "9102", "210", "7654321", 10_000, 330, PROCESS_DATE, false);
        TransferExecutionService service = service(em);

        assertThat(service.execute(id, PROCESS_DATE).outcome()).isEqualTo(Outcome.EXECUTED);
        assertThat(service.findExecutableIds(PROCESS_DATE)).doesNotContain(id);
        assertThat(service.execute(id, PROCESS_DATE).outcome()).isEqualTo(Outcome.SKIPPED);

        assertThat(TestData.findAccount(em, from).getBalance()).isEqualTo(100_000 - 10_330);
        assertThat(histories(id)).hasSize(2);
    }

    @Test
    void 処理日が実行予定日と違えば実行しない() {
        long from = TestData.account(em, "001", 100_000, AccountStatus.ACTIVE);
        long id = TestData.reservation(em, from, "9102", "210", "7654321", 10_000, 330, PROCESS_DATE, false);
        assertThat(service(em).execute(id, PROCESS_DATE.plusDays(1)).outcome()).isEqualTo(Outcome.SKIPPED);
        assertThat(TestData.findReservation(em, id).getStatus()).isEqualTo(TransferStatus.APPROVED);
    }

    @Test
    void 実行対象は予約ID昇順() {
        long from = TestData.account(em, "003", 1_000_000, AccountStatus.ACTIVE);
        LocalDate date = LocalDate.of(2027, 3, 2);
        long a = TestData.reservation(em, from, "9102", "210", "7654321", 1_000, 330, date, false);
        long b = TestData.reservation(em, from, "9102", "210", "7654321", 2_000, 330, date, false);
        long pending = TestData.reservation(em, from, "9102", "210", "7654321", 3_000, 330, date, true);
        em.clear();
        assertThat(service(em).findExecutableIds(date)).containsSubsequence(a, b).doesNotContain(pending);
    }

    @Test
    void 実行予定日を過ぎた承認待ちは承認期限切れで取り消す() {
        long from = TestData.account(em, "001", 100_000, AccountStatus.ACTIVE);
        // 初期データに影響しないよう、初期データより前の日付で確認する
        LocalDate past = LocalDate.of(2026, 1, 5);
        long pending = TestData.reservation(em, from, "9102", "210", "7654321", 1_500_000, 550, past, true);
        long approved = TestData.reservation(em, from, "9102", "210", "7654321", 1_000, 330, past, false);

        int expired = PostgresTestSupport.inTx(em, e -> service(em).expirePending(past));

        assertThat(expired).isEqualTo(1);
        assertThat(TestData.findReservation(em, pending).getStatus()).isEqualTo(TransferStatus.CANCELLED);
        assertThat(TestData.findReservation(em, pending).getFailureCode()).isEqualTo(FailureCode.APPROVAL_EXPIRED);
        assertThat(TestData.findReservation(em, approved).getStatus()).isEqualTo(TransferStatus.APPROVED);
    }

    @Test
    void 同一口座の予約を並行実行しても残高がマイナスにならない() throws Exception {
        long from = TestData.account(em, "001", 100_000, AccountStatus.ACTIVE);
        long to = TestData.account(em, "001", 0, AccountStatus.ACTIVE);
        String toNumber = TestData.findAccount(em, to).getAccountNumber();
        int count = 10;
        long amount = 15_000;
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(TestData.reservation(em, from, "9101", "001", toNumber, amount, 0, PROCESS_DATE, false));
        }

        ExecutorService pool = Executors.newFixedThreadPool(count);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Result>> futures = new ArrayList<>();
        for (long id : ids) {
            futures.add(pool.submit(() -> {
                EntityManager threadEm = emf.createEntityManager();
                try {
                    start.await();
                    return service(threadEm).execute(id, PROCESS_DATE);
                } finally {
                    threadEm.close();
                }
            }));
        }
        start.countDown();
        List<Result> results = new ArrayList<>();
        for (Future<Result> f : futures) {
            results.add(f.get());
        }
        pool.shutdown();

        long executed = results.stream().filter(r -> r.outcome() == Outcome.EXECUTED).count();
        Account fromAfter = TestData.findAccount(em, from);
        Account toAfter = TestData.findAccount(em, to);

        assertThat(fromAfter.getBalance()).isGreaterThanOrEqualTo(0);
        assertThat(executed).isBetween(1L, 6L);
        assertThat(fromAfter.getBalance()).isEqualTo(100_000 - executed * amount);
        assertThat(toAfter.getBalance()).isEqualTo(executed * amount);
        assertThat(results).allSatisfy(r -> assertThat(r.outcome()).isIn(Outcome.EXECUTED, Outcome.FAILED));
        for (long id : ids) {
            assertThat(TestData.findReservation(em, id).getStatus()).isIn(TransferStatus.EXECUTED, TransferStatus.FAILED);
        }
    }
}
