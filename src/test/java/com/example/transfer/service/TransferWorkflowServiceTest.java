package com.example.transfer.service;

import com.example.transfer.common.AuditAction;
import com.example.transfer.common.AuditLogger;
import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;
import com.example.transfer.common.Operator;
import com.example.transfer.common.SystemClock;
import com.example.transfer.domain.AccountType;
import com.example.transfer.domain.TransferReservation;
import com.example.transfer.domain.TransferStatus;
import com.example.transfer.repository.TransferReservationRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 承認・差戻し・取消のルール（SPEC 2章・4章）。 */
class TransferWorkflowServiceTest {

    private static final Operator OPERATOR01 = new Operator("operator01", Set.of(Operator.ROLE_OPERATOR));
    private static final Operator OPERATOR02 = new Operator("operator02", Set.of(Operator.ROLE_OPERATOR));
    private static final Operator APPROVER01 = new Operator("approver01",
            Set.of(Operator.ROLE_APPROVER, Operator.ROLE_OPERATOR));
    private static final LocalDate SCHEDULED = LocalDate.of(2026, 12, 10);

    private final TransferReservationRepository repository = mock(TransferReservationRepository.class);
    private final AuditLogger audit = mock(AuditLogger.class);

    private TransferWorkflowService service(String now) {
        Clock clock = Clock.fixed(OffsetDateTime.parse(now).toInstant(), SystemClock.ZONE);
        return new TransferWorkflowService(repository, audit, new SystemClock(clock));
    }

    private TransferReservation reservation(String createdBy, boolean pending) {
        TransferReservation r = TransferReservation.register(null, "9102", "210", AccountType.ORDINARY, "1234567",
                "ヤマダ", 1_000_000, 550, SCHEDULED, null, createdBy, OffsetDateTime.parse("2026-12-08T10:00:00+09:00"));
        r.decideApproval(pending);
        when(repository.find(1L)).thenReturn(Optional.of(r));
        return r;
    }

    private static void assertError(Runnable action, MessageId expected) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getMessageId()).isEqualTo(expected);
    }

    @Test
    void 承認者は他人の予約を承認できる() {
        TransferReservation r = reservation("operator01", true);
        service("2026-12-09T10:00:00+09:00").approve(1L, 0, APPROVER01);
        assertThat(r.getStatus()).isEqualTo(TransferStatus.APPROVED);
        assertThat(r.getApprovedBy()).isEqualTo("approver01");
        verify(audit).record(eq("approver01"), eq(AuditAction.TRANSFER_APPROVE), any(), anyMap());
    }

    @Test
    void 自分が登録した予約は承認者でも承認できない() {
        reservation("approver01", true);
        assertError(() -> service("2026-12-09T10:00:00+09:00").approve(1L, 0, APPROVER01), MessageId.SELF_APPROVAL);
        assertError(() -> service("2026-12-09T10:00:00+09:00").reject(1L, 0, "理由", APPROVER01),
                MessageId.SELF_APPROVAL);
    }

    @Test
    void 窓口担当者は承認できない() {
        reservation("operator01", true);
        assertError(() -> service("2026-12-09T10:00:00+09:00").approve(1L, 0, OPERATOR02), MessageId.APPROVER_ONLY);
    }

    @Test
    void 実行予定日の21時以降は承認できない() {
        reservation("operator01", true);
        assertError(() -> service("2026-12-10T21:00:00+09:00").approve(1L, 0, APPROVER01), MessageId.CUTOFF_PASSED);
    }

    @Test
    void 実行予定日の21時より前なら承認できる() {
        TransferReservation r = reservation("operator01", true);
        service("2026-12-10T20:59:59+09:00").approve(1L, 0, APPROVER01);
        assertThat(r.getStatus()).isEqualTo(TransferStatus.APPROVED);
    }

    @Test
    void 画面表示後に更新されていたら競合エラー() {
        reservation("operator01", true);
        assertError(() -> service("2026-12-09T10:00:00+09:00").approve(1L, 5, APPROVER01), MessageId.CONCURRENT_UPDATE);
    }

    @Test
    void 承認済の予約は承認できない() {
        reservation("operator01", false);
        assertError(() -> service("2026-12-09T10:00:00+09:00").approve(1L, 0, APPROVER01),
                MessageId.INVALID_STATUS_TRANSITION);
    }

    @Test
    void 差戻しには理由が必要で200文字まで() {
        reservation("operator01", true);
        TransferWorkflowService s = service("2026-12-09T10:00:00+09:00");
        assertError(() -> s.reject(1L, 0, " ", APPROVER01), MessageId.REJECT_REASON_REQUIRED);
        assertError(() -> s.reject(1L, 0, "あ".repeat(201), APPROVER01), MessageId.REJECT_REASON_LENGTH);
        s.reject(1L, 0, "あ".repeat(200), APPROVER01);
    }

    @Test
    void 取消は登録者本人か承認者() {
        TransferWorkflowService s = service("2026-12-09T10:00:00+09:00");
        reservation("operator01", false);
        assertError(() -> s.cancel(1L, 0, OPERATOR02), MessageId.CANCEL_NOT_ALLOWED);

        TransferReservation own = reservation("operator01", false);
        s.cancel(1L, 0, OPERATOR01);
        assertThat(own.getStatus()).isEqualTo(TransferStatus.CANCELLED);

        TransferReservation byApprover = reservation("operator01", true);
        s.cancel(1L, 0, APPROVER01);
        assertThat(byApprover.getStatus()).isEqualTo(TransferStatus.CANCELLED);
    }

    @Test
    void 取消済の予約は取り消せない() {
        TransferWorkflowService s = service("2026-12-09T10:00:00+09:00");
        TransferReservation r = reservation("operator01", false);
        r.cancel();
        assertError(() -> s.cancel(1L, 0, OPERATOR01), MessageId.INVALID_STATUS_TRANSITION);
    }

    @Test
    void 存在しない予約() {
        when(repository.find(9L)).thenReturn(Optional.empty());
        assertError(() -> service("2026-12-09T10:00:00+09:00").cancel(9L, 0, OPERATOR01), MessageId.TRANSFER_NOT_FOUND);
    }
}
