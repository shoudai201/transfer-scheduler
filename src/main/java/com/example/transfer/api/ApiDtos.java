package com.example.transfer.api;

import com.example.transfer.domain.Bank;
import com.example.transfer.domain.Branch;
import com.example.transfer.service.TransferView;
import jakarta.json.bind.annotation.JsonbPropertyOrder;

import java.time.format.DateTimeFormatter;

/**
 * API 用の DTO（JSON の形は SPEC 8章）。
 * 日付・日時は JSON プロバイダの設定に左右されないよう、ISO-8601 の文字列にしてから渡す（日時は +09:00）。
 */
public final class ApiDtos {

    private ApiDtos() {
    }

    @JsonbPropertyOrder({"branchCode", "type", "number"})
    public record FromAccount(String branchCode, String type, String number) {
    }

    @JsonbPropertyOrder({"bankCode", "bankName", "branchCode", "branchName", "type", "number", "holderName"})
    public record Destination(String bankCode, String bankName, String branchCode, String branchName, String type,
                              String number, String holderName) {
    }

    @JsonbPropertyOrder({"id", "status", "fromAccount", "to", "amount", "fee", "scheduledDate", "createdBy",
            "createdAt"})
    public record TransferResponse(long id, String status, FromAccount fromAccount, Destination to, long amount,
                                   long fee, String scheduledDate, String createdBy, String createdAt) {

        static TransferResponse of(TransferView v) {
            return new TransferResponse(v.id(), v.status().name(),
                    new FromAccount(v.fromBranchCode(), v.fromAccountType().name(), v.fromAccountNumber()),
                    new Destination(v.toBankCode(), v.toBankName(), v.toBranchCode(), v.toBranchName(),
                            v.toAccountType().name(), v.toAccountNumber(), v.toHolderName()),
                    v.amount(), v.fee(), v.scheduledDate().format(DateTimeFormatter.ISO_LOCAL_DATE), v.createdBy(),
                    v.createdAt().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        }
    }

    @JsonbPropertyOrder({"bankCode", "bankName", "bankNameKana", "ownBank"})
    public record BankResponse(String bankCode, String bankName, String bankNameKana, boolean ownBank) {

        static BankResponse of(Bank b) {
            return new BankResponse(b.getBankCode(), b.getBankName(), b.getBankNameKana(), b.isOwnBank());
        }
    }

    @JsonbPropertyOrder({"bankCode", "branchCode", "branchName", "branchNameKana"})
    public record BranchResponse(String bankCode, String branchCode, String branchName, String branchNameKana) {

        static BranchResponse of(Branch b) {
            return new BranchResponse(b.getBankCode(), b.getBranchCode(), b.getBranchName(), b.getBranchNameKana());
        }
    }

    /** エラー形式（RFC 9457 の簡易版）。 */
    @JsonbPropertyOrder({"type", "title", "status", "detail", "code"})
    public record Problem(String type, String title, int status, String detail, String code) {

        static Problem of(int status, String title, String detail, String code) {
            return new Problem("about:blank", title, status, detail, code);
        }
    }
}
