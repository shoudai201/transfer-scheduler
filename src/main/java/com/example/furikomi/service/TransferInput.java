package com.example.furikomi.service;

import com.example.furikomi.domain.AccountType;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 振込予約の入力値（画面・API 共通）。必須チェックは {@link TransferInputValidator} で行うため null を許す。
 */
public record TransferInput(Long fromAccountId, String toBankCode, String toBranchCode, AccountType toAccountType,
                            String toAccountNumber, String toHolderName, Long amount, LocalDate scheduledDate,
                            String memo) implements Serializable {
}
