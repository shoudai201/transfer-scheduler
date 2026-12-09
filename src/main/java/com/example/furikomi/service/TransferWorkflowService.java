package com.example.furikomi.service;

import com.example.furikomi.common.AuditAction;
import com.example.furikomi.common.AuditLogger;
import com.example.furikomi.common.BusinessException;
import com.example.furikomi.common.MessageId;
import com.example.furikomi.common.Operator;
import com.example.furikomi.common.SystemClock;
import com.example.furikomi.domain.TransferReservation;
import com.example.furikomi.domain.TransferStatus;
import com.example.furikomi.repository.TransferReservationRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 承認・差戻し・取消（SPEC 4章）。
 * 画面で表示した version と違えば「他の利用者が更新しました」とする（楽観ロック。SPEC 13章）。
 */
@Stateless
public class TransferWorkflowService {

    /** 実行予定日のこの時刻以降は取消・承認・差戻しを受け付けない（SPEC 4章）。 */
    public static final LocalTime CUTOFF = LocalTime.of(21, 0);
    public static final int MAX_REJECT_REASON_LENGTH = 200;

    @Inject
    TransferReservationRepository reservationRepository;
    @Inject
    AuditLogger auditLogger;
    @Inject
    SystemClock clock;

    public TransferWorkflowService() {
    }

    /** テスト用。 */
    public TransferWorkflowService(TransferReservationRepository reservationRepository, AuditLogger auditLogger,
                                   SystemClock clock) {
        this.reservationRepository = reservationRepository;
        this.auditLogger = auditLogger;
        this.clock = clock;
    }

    public void approve(long id, int expectedVersion, Operator operator) {
        requireApprover(operator);
        TransferReservation r = load(id, expectedVersion);
        requireNotSelf(r, operator);
        requireTransition(r, TransferStatus.APPROVED);
        requireBeforeCutoff(r);
        TransferStatus before = r.getStatus();
        r.approve(operator.userId(), clock.now());
        audit(operator, AuditAction.TRANSFER_APPROVE, r, before, null);
    }

    public void reject(long id, int expectedVersion, String reason, Operator operator) {
        requireApprover(operator);
        if (reason == null || reason.isBlank()) {
            throw BusinessException.ofField("rejectReason", MessageId.REJECT_REASON_REQUIRED);
        }
        if (reason.codePointCount(0, reason.length()) > MAX_REJECT_REASON_LENGTH) {
            throw BusinessException.ofField("rejectReason", MessageId.REJECT_REASON_LENGTH, MAX_REJECT_REASON_LENGTH);
        }
        TransferReservation r = load(id, expectedVersion);
        requireNotSelf(r, operator);
        requireTransition(r, TransferStatus.REJECTED);
        requireBeforeCutoff(r);
        TransferStatus before = r.getStatus();
        r.reject(operator.userId(), reason.strip(), clock.now());
        audit(operator, AuditAction.TRANSFER_REJECT, r, before, reason.strip());
    }

    /** 取消。登録者本人または APPROVER が、実行前（承認待ち・承認済）に限り行える。 */
    public void cancel(long id, int expectedVersion, Operator operator) {
        TransferReservation r = load(id, expectedVersion);
        if (!isCancelAllowedFor(r.getCreatedBy(), operator)) {
            throw new BusinessException(MessageId.CANCEL_NOT_ALLOWED);
        }
        requireTransition(r, TransferStatus.CANCELLED);
        requireBeforeCutoff(r);
        TransferStatus before = r.getStatus();
        r.cancel();
        audit(operator, AuditAction.TRANSFER_CANCEL, r, before, null);
    }

    /** 画面で取消ボタンを出すかどうか。 */
    public boolean canCancel(TransferView v, Operator operator) {
        return v.status().isCancellable() && isCancelAllowedFor(v.createdBy(), operator)
                && isBeforeCutoff(v.scheduledDate().atTime(CUTOFF));
    }

    /** 画面で承認ボタンを活性にするかどうか（自分の登録は不可）。 */
    public boolean canApprove(TransferView v, Operator operator) {
        return operator.isApprover() && v.status() == TransferStatus.PENDING_APPROVAL
                && !v.createdBy().equals(operator.userId()) && isBeforeCutoff(v.scheduledDate().atTime(CUTOFF));
    }

    private static boolean isCancelAllowedFor(String createdBy, Operator operator) {
        return operator.isApprover() || createdBy.equals(operator.userId());
    }

    private boolean isBeforeCutoff(LocalDateTime cutoff) {
        return clock.localNow().isBefore(cutoff);
    }

    private TransferReservation load(long id, int expectedVersion) {
        TransferReservation r = reservationRepository.find(id)
                .orElseThrow(() -> new BusinessException(MessageId.TRANSFER_NOT_FOUND));
        if (r.getVersion() != expectedVersion) {
            throw new BusinessException(MessageId.CONCURRENT_UPDATE);
        }
        return r;
    }

    private static void requireApprover(Operator operator) {
        if (!operator.isApprover()) {
            throw new BusinessException(MessageId.APPROVER_ONLY);
        }
    }

    private static void requireNotSelf(TransferReservation r, Operator operator) {
        if (r.getCreatedBy().equals(operator.userId())) {
            throw new BusinessException(MessageId.SELF_APPROVAL);
        }
    }

    private static void requireTransition(TransferReservation r, TransferStatus next) {
        // 遷移不可ならここで BusinessException（期限より先に状態の誤りを伝える）
        r.getStatus().transitionTo(next);
    }

    private void requireBeforeCutoff(TransferReservation r) {
        if (!isBeforeCutoff(r.getScheduledDate().atTime(CUTOFF))) {
            throw new BusinessException(MessageId.CUTOFF_PASSED);
        }
    }

    private void audit(Operator operator, AuditAction action, TransferReservation r, TransferStatus before,
                       String reason) {
        auditLogger.record(operator.userId(), action, String.valueOf(r.getReservationId()), AuditLogger.detail(
                "fromStatus", before.name(), "toStatus", r.getStatus().name(), "reason", reason));
    }
}
