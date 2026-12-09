package com.example.transfer.domain;

import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * 振込予約。状態は {@link TransferStatus#transitionTo(TransferStatus)} を通してだけ変わる（setStatus は公開しない）。
 * 振込先は銀行・支店マスタへの参照ではなく値として持つ（SPEC 11.1）。
 */
@Entity
@Table(name = "transfer_reservation")
public class TransferReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_id")
    private Long reservationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_account_id")
    private Account fromAccount;

    @Column(name = "to_bank_code", length = 4, nullable = false)
    private String toBankCode;

    @Column(name = "to_branch_code", length = 3, nullable = false)
    private String toBranchCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_account_type", nullable = false)
    private AccountType toAccountType;

    @Column(name = "to_account_number", length = 7, nullable = false)
    private String toAccountNumber;

    @Column(name = "to_holder_name", nullable = false)
    private String toHolderName;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "fee", nullable = false)
    private long fee;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TransferStatus status;

    @Column(name = "memo")
    private String memo;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_code")
    private FailureCode failureCode;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "created_by", nullable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "approved_by")
    private String approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "executed_at")
    private OffsetDateTime executedAt;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    protected TransferReservation() {
    }

    /** 登録直後（REGISTERED）の予約を作る。 */
    public static TransferReservation register(Account fromAccount, String toBankCode, String toBranchCode,
                                               AccountType toAccountType, String toAccountNumber, String toHolderName,
                                               long amount, long fee, LocalDate scheduledDate, String memo,
                                               String createdBy, OffsetDateTime createdAt) {
        TransferReservation r = new TransferReservation();
        r.fromAccount = fromAccount;
        r.toBankCode = toBankCode;
        r.toBranchCode = toBranchCode;
        r.toAccountType = toAccountType;
        r.toAccountNumber = toAccountNumber;
        r.toHolderName = toHolderName;
        r.amount = amount;
        r.fee = fee;
        r.scheduledDate = scheduledDate;
        r.memo = memo;
        r.createdBy = createdBy;
        r.createdAt = createdAt;
        r.status = TransferStatus.REGISTERED;
        return r;
    }

    private void changeStatus(TransferStatus next) {
        this.status = this.status.transitionTo(next);
    }

    /** 承認要否判定（REGISTERED → PENDING_APPROVAL / APPROVED）。 */
    public void decideApproval(boolean approvalRequired) {
        changeStatus(approvalRequired ? TransferStatus.PENDING_APPROVAL : TransferStatus.APPROVED);
    }

    /** 承認者による承認。REGISTERED → APPROVED は承認要否判定の遷移なので、ここでは承認待ちからのみ許す。 */
    public void approve(String approver, OffsetDateTime at) {
        if (status != TransferStatus.PENDING_APPROVAL) {
            throw new BusinessException(MessageId.INVALID_STATUS_TRANSITION, status.label(), TransferStatus.APPROVED.label());
        }
        changeStatus(TransferStatus.APPROVED);
        this.approvedBy = approver;
        this.approvedAt = at;
    }

    public void reject(String approver, String reason, OffsetDateTime at) {
        changeStatus(TransferStatus.REJECTED);
        this.approvedBy = approver;
        this.approvedAt = at;
        this.rejectReason = reason;
    }

    public void cancel() {
        changeStatus(TransferStatus.CANCELLED);
    }

    /** 承認期限切れによる取消（バッチ）。 */
    public void expire() {
        changeStatus(TransferStatus.CANCELLED);
        this.failureCode = FailureCode.APPROVAL_EXPIRED;
    }

    public void markExecuted(OffsetDateTime at) {
        changeStatus(TransferStatus.EXECUTED);
        this.executedAt = at;
    }

    public void markFailed(FailureCode code, OffsetDateTime at) {
        changeStatus(TransferStatus.FAILED);
        this.failureCode = code;
        this.executedAt = at;
    }

    /** 出金合計（金額＋手数料）。 */
    public long totalWithdrawal() {
        return amount + fee;
    }

    public Long getReservationId() {
        return reservationId;
    }

    public Account getFromAccount() {
        return fromAccount;
    }

    public String getToBankCode() {
        return toBankCode;
    }

    public String getToBranchCode() {
        return toBranchCode;
    }

    public AccountType getToAccountType() {
        return toAccountType;
    }

    public String getToAccountNumber() {
        return toAccountNumber;
    }

    public String getToHolderName() {
        return toHolderName;
    }

    public long getAmount() {
        return amount;
    }

    public long getFee() {
        return fee;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public String getMemo() {
        return memo;
    }

    public FailureCode getFailureCode() {
        return failureCode;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public OffsetDateTime getApprovedAt() {
        return approvedAt;
    }

    public OffsetDateTime getExecutedAt() {
        return executedAt;
    }

    public int getVersion() {
        return version;
    }
}
