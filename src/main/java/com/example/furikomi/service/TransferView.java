package com.example.furikomi.service;

import com.example.furikomi.common.SystemClock;
import com.example.furikomi.domain.Account;
import com.example.furikomi.domain.AccountType;
import com.example.furikomi.domain.FailureCode;
import com.example.furikomi.domain.TransferReservation;
import com.example.furikomi.domain.TransferStatus;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * 振込予約の表示用（画面・API 共通）。銀行名・支店名はマスタから引いた現在の名称。
 */
public record TransferView(
        long id,
        TransferStatus status,
        LocalDate scheduledDate,
        long fromAccountId,
        String fromBranchCode,
        AccountType fromAccountType,
        String fromAccountNumber,
        String fromHolderName,
        String toBankCode,
        String toBankName,
        String toBranchCode,
        String toBranchName,
        AccountType toAccountType,
        String toAccountNumber,
        String toHolderName,
        long amount,
        long fee,
        String memo,
        FailureCode failureCode,
        String rejectReason,
        String createdBy,
        OffsetDateTime createdAt,
        String approvedBy,
        OffsetDateTime approvedAt,
        OffsetDateTime executedAt,
        int version) implements Serializable {

    public static TransferView of(TransferReservation r, String toBankName, String toBranchName) {
        Account from = r.getFromAccount();
        return new TransferView(r.getReservationId(), r.getStatus(), r.getScheduledDate(), from.getAccountId(),
                from.getBranchCode(), from.getAccountType(), from.getAccountNumber(), from.getHolderNameKana(),
                r.getToBankCode(), toBankName, r.getToBranchCode(), toBranchName, r.getToAccountType(),
                r.getToAccountNumber(), r.getToHolderName(), r.getAmount(), r.getFee(), r.getMemo(),
                r.getFailureCode(), r.getRejectReason(), r.getCreatedBy(), SystemClock.toLocalZone(r.getCreatedAt()),
                r.getApprovedBy(), SystemClock.toLocalZone(r.getApprovedAt()),
                SystemClock.toLocalZone(r.getExecutedAt()), r.getVersion());
    }

    public long total() {
        return amount + fee;
    }

    public String fromDisplay() {
        return fromBranchCode + "-" + fromAccountType.label() + "-" + fromAccountNumber;
    }

    public String toDisplay() {
        return toAccountType.label() + " " + toAccountNumber;
    }
}
