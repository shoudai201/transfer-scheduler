package com.example.transfer.domain;

/** 実行エラー・取消の理由コード（SPEC 5.5、DECISIONS.md D34・D43）。 */
public enum FailureCode {
    INSUFFICIENT_BALANCE("残高不足"),
    CONFLICT("更新競合"),
    FROM_ACCOUNT_CLOSED("振込元口座が解約済み"),
    TO_ACCOUNT_INVALID("振込先口座が無効"),
    APPROVAL_EXPIRED("承認期限切れ");

    private final String label;

    FailureCode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
