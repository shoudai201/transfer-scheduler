package com.example.transfer.service;

import java.util.function.Supplier;

/**
 * 処理を新しいトランザクションで実行する。AP サーバ上では EJB（REQUIRES_NEW）、結合テストでは Java SE の実装を使う。
 */
public interface TransactionRunner {

    <T> T requiresNew(Supplier<T> work);
}
