package com.example.transfer.common;

import java.io.Serializable;
import java.util.Set;

/**
 * 操作者（ログインユーザー・バッチ・API クライアント）。service 層の権限判定に使う。
 */
public record Operator(String userId, Set<String> roles) implements Serializable {

    public static final String ROLE_OPERATOR = "OPERATOR";
    public static final String ROLE_APPROVER = "APPROVER";
    public static final String ROLE_API_CLIENT = "API_CLIENT";

    /** バッチの操作者 ID（SPEC 10章）。 */
    public static final Operator SYSTEM = new Operator("SYSTEM", Set.of());

    public Operator {
        roles = Set.copyOf(roles);
    }

    public boolean isApprover() {
        return roles.contains(ROLE_APPROVER);
    }
}
