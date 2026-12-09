package com.example.furikomi.testsupport;

import com.example.furikomi.service.TransactionRunner;
import jakarta.persistence.EntityManager;

import java.util.function.Supplier;

/** {@link TransactionRunner} の Java SE 実装（結合テスト用）。毎回 EntityManager を空にして新しいトランザクションで実行する。 */
public class SeTransactionRunner implements TransactionRunner {

    private final EntityManager em;

    public SeTransactionRunner(EntityManager em) {
        this.em = em;
    }

    @Override
    public <T> T requiresNew(Supplier<T> work) {
        return PostgresTestSupport.inTx(em, e -> work.get());
    }
}
