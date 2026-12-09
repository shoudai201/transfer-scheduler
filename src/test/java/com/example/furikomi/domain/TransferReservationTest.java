package com.example.furikomi.domain;

import com.example.furikomi.common.BusinessException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 予約エンティティの状態遷移メソッド。 */
class TransferReservationTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-09T10:00:00+09:00");

    private static TransferReservation newReservation() {
        return TransferReservation.register(null, "9102", "210", AccountType.ORDINARY, "1234567", "ヤマダ　タロウ",
                50_000, 550, LocalDate.of(2026, 12, 10), null, "operator01", NOW);
    }

    @Test
    void 登録直後は登録済で承認要否判定で次の状態になる() {
        TransferReservation r = newReservation();
        assertThat(r.getStatus()).isEqualTo(TransferStatus.REGISTERED);
        r.decideApproval(true);
        assertThat(r.getStatus()).isEqualTo(TransferStatus.PENDING_APPROVAL);

        TransferReservation small = newReservation();
        small.decideApproval(false);
        assertThat(small.getStatus()).isEqualTo(TransferStatus.APPROVED);
    }

    @Test
    void 承認は承認待ちからだけ() {
        TransferReservation r = newReservation();
        assertThatThrownBy(() -> r.approve("approver01", NOW)).isInstanceOf(BusinessException.class);
        r.decideApproval(false);
        assertThatThrownBy(() -> r.approve("approver01", NOW)).isInstanceOf(BusinessException.class);

        TransferReservation pending = newReservation();
        pending.decideApproval(true);
        pending.approve("approver01", NOW);
        assertThat(pending.getStatus()).isEqualTo(TransferStatus.APPROVED);
        assertThat(pending.getApprovedBy()).isEqualTo("approver01");
    }

    @Test
    void 差戻しは理由を記録する() {
        TransferReservation r = newReservation();
        r.decideApproval(true);
        r.reject("approver01", "確認不足", NOW);
        assertThat(r.getStatus()).isEqualTo(TransferStatus.REJECTED);
        assertThat(r.getRejectReason()).isEqualTo("確認不足");
        assertThatThrownBy(r::cancel).isInstanceOf(BusinessException.class);
    }

    @Test
    void 承認期限切れは取消として記録する() {
        TransferReservation r = newReservation();
        r.decideApproval(true);
        r.expire();
        assertThat(r.getStatus()).isEqualTo(TransferStatus.CANCELLED);
        assertThat(r.getFailureCode()).isEqualTo(FailureCode.APPROVAL_EXPIRED);
    }

    @Test
    void 実行済と実行エラーは終端() {
        TransferReservation ok = newReservation();
        ok.decideApproval(false);
        ok.markExecuted(NOW);
        assertThatThrownBy(() -> ok.markFailed(FailureCode.CONFLICT, NOW)).isInstanceOf(BusinessException.class);

        TransferReservation ng = newReservation();
        ng.decideApproval(false);
        ng.markFailed(FailureCode.INSUFFICIENT_BALANCE, NOW);
        assertThat(ng.getFailureCode()).isEqualTo(FailureCode.INSUFFICIENT_BALANCE);
        assertThatThrownBy(() -> ng.markExecuted(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 出金合計は金額と手数料の和() {
        assertThat(newReservation().totalWithdrawal()).isEqualTo(50_550);
    }
}
