package com.example.transfer.domain;

import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;

import java.util.EnumSet;
import java.util.Set;

/**
 * 振込予約の状態と、許可される遷移（SPEC 4章）。
 * 状態の変更は必ず {@link #transitionTo(TransferStatus)} を通す。
 */
public enum TransferStatus {

    REGISTERED("登録済"),
    PENDING_APPROVAL("承認待ち"),
    APPROVED("承認済"),
    REJECTED("差戻し"),
    CANCELLED("取消"),
    EXECUTED("実行済"),
    FAILED("実行エラー");

    private final String label;

    TransferStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** この状態から遷移できる状態。 */
    public Set<TransferStatus> nextStatuses() {
        return switch (this) {
            case REGISTERED -> EnumSet.of(APPROVED, PENDING_APPROVAL);
            case PENDING_APPROVAL -> EnumSet.of(APPROVED, REJECTED, CANCELLED);
            case APPROVED -> EnumSet.of(CANCELLED, EXECUTED, FAILED);
            case REJECTED, CANCELLED, EXECUTED, FAILED -> EnumSet.noneOf(TransferStatus.class);
        };
    }

    public boolean canTransitionTo(TransferStatus next) {
        return next != null && nextStatuses().contains(next);
    }

    /**
     * 遷移後の状態を返す。許可されない遷移は {@link BusinessException}。
     */
    public TransferStatus transitionTo(TransferStatus next) {
        if (!canTransitionTo(next)) {
            throw new BusinessException(MessageId.INVALID_STATUS_TRANSITION, label, next == null ? "-" : next.label);
        }
        return next;
    }

    /** 終端状態（以後の操作は不可）。 */
    public boolean isTerminal() {
        return nextStatuses().isEmpty();
    }

    /** 実行前で取消できる状態。 */
    public boolean isCancellable() {
        return canTransitionTo(CANCELLED);
    }
}
