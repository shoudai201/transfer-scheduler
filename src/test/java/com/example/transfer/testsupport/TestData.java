package com.example.transfer.testsupport;

import com.example.transfer.domain.Account;
import com.example.transfer.domain.AccountStatus;
import com.example.transfer.domain.AccountType;
import com.example.transfer.domain.Customer;
import com.example.transfer.domain.TransferReservation;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.concurrent.atomic.AtomicInteger;

/** 結合テスト用のデータ作成（初期データと衝突しない口座番号 8000000 番台を使う）。 */
public final class TestData {

    private static final AtomicInteger SEQ = new AtomicInteger((int) (System.nanoTime() % 100_000));
    public static final OffsetDateTime CREATED = OffsetDateTime.parse("2026-12-01T10:00:00+09:00");

    private TestData() {
    }

    public static String nextAccountNumber() {
        return String.valueOf(8_000_000 + SEQ.incrementAndGet() % 1_000_000);
    }

    /** 口座を作り、account_id を返す。 */
    public static long account(EntityManager em, String branchCode, long balance, AccountStatus status) {
        return PostgresTestSupport.inTx(em, e -> {
            Customer c = new Customer("試験　太郎", "シケン　タロウ", null, CREATED);
            e.persist(c);
            Account a = new Account(c, branchCode, AccountType.ORDINARY, nextAccountNumber(), "シケン　タロウ", balance,
                    status);
            e.persist(a);
            e.flush();
            return a.getAccountId();
        });
    }

    public static Account findAccount(EntityManager em, long id) {
        em.clear();
        return em.find(Account.class, id);
    }

    /** 承認済（approvalRequired=false）または承認待ちの予約を作り、reservation_id を返す。 */
    public static long reservation(EntityManager em, long fromAccountId, String toBank, String toBranch,
                                   String toNumber, long amount, long fee, LocalDate scheduledDate,
                                   boolean pending) {
        return PostgresTestSupport.inTx(em, e -> {
            Account from = e.find(Account.class, fromAccountId);
            TransferReservation r = TransferReservation.register(from, toBank, toBranch, AccountType.ORDINARY,
                    toNumber, "シケン　ハナコ", amount, fee, scheduledDate, null, "operator01", CREATED);
            r.decideApproval(pending);
            e.persist(r);
            e.flush();
            return r.getReservationId();
        });
    }

    public static TransferReservation findReservation(EntityManager em, long id) {
        em.clear();
        return em.find(TransferReservation.class, id);
    }
}
