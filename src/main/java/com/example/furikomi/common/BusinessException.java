package com.example.furikomi.common;

import jakarta.ejb.ApplicationException;

import java.util.List;

/**
 * 業務エラー。メッセージ ID と埋め込み値を持ち、本文は messages.properties から取る。
 * 入力チェックでは複数の違反（項目名付き）をまとめて持てる。
 * EJB の境界をそのまま越え（EJBException に包まれない）、トランザクションは巻き戻す。
 */
@ApplicationException(rollback = true)
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 1 件の違反。field は画面の項目名（項目に紐づかない場合は null）。 */
    public record Violation(String field, MessageId messageId, Object... args) {

        public String message() {
            return Messages.format(messageId, args);
        }
    }

    private final transient List<Violation> violations;

    public BusinessException(MessageId messageId, Object... args) {
        this(List.of(new Violation(null, messageId, args)));
    }

    public BusinessException(List<Violation> violations) {
        super(violations.isEmpty() ? "" : violations.get(0).message());
        if (violations.isEmpty()) {
            throw new IllegalArgumentException("violations must not be empty");
        }
        this.violations = List.copyOf(violations);
    }

    public static BusinessException ofField(String field, MessageId messageId, Object... args) {
        return new BusinessException(List.of(new Violation(field, messageId, args)));
    }

    /** 最初の違反のメッセージ ID。 */
    public MessageId getMessageId() {
        return violations.get(0).messageId();
    }

    public List<Violation> getViolations() {
        return violations;
    }
}
