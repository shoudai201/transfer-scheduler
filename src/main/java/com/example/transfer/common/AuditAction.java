package com.example.transfer.common;

/**
 * 監査ログの操作種別（SPEC 10章）。
 */
public enum AuditAction {
    LOGIN("ログイン"),
    LOGIN_FAILED("ログイン失敗"),
    TRANSFER_REGISTER("予約登録"),
    TRANSFER_APPROVAL_CHECK("承認要否判定"),
    TRANSFER_APPROVE("承認"),
    TRANSFER_REJECT("差戻し"),
    TRANSFER_CANCEL("取消"),
    TRANSFER_EXPIRE("承認期限切れ"),
    TRANSFER_EXECUTE("振込実行"),
    TRANSFER_EXECUTE_FAILED("振込実行エラー"),
    BATCH_RUN("バッチ実行"),
    CSV_EXPORT("CSV出力"),
    API_QUERY("API照会");

    private final String label;

    AuditAction(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 振込予約の状態を変える操作か（状態履歴に出す対象）。 */
    public boolean isTransferStatusChange() {
        return name().startsWith("TRANSFER_");
    }
}
