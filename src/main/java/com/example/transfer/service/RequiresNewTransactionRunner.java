package com.example.transfer.service;

import jakarta.ejb.Local;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;

import java.util.function.Supplier;

/** {@link TransactionRunner} の EJB 実装。 */
@Stateless
@Local(TransactionRunner.class)
public class RequiresNewTransactionRunner implements TransactionRunner {

    @Override
    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public <T> T requiresNew(Supplier<T> work) {
        return work.get();
    }
}
