package com.example.transfer.web.security;

import jakarta.annotation.security.DeclareRoles;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.security.enterprise.identitystore.DatabaseIdentityStoreDefinition;
import jakarta.security.enterprise.identitystore.Pbkdf2PasswordHash;

/**
 * 利用者の認証は APP_USER テーブル（PBKDF2 ハッシュ）で行う（SPEC 2章）。
 * APPROVER には OPERATOR のグループも付ける（DECISIONS.md D21）。
 */
@DatabaseIdentityStoreDefinition(
        dataSourceLookup = "java:app/jdbc/transfer",
        callerQuery = "select password_hash from app_user where user_id = ? and enabled",
        groupsQuery = "select g.role from app_user u"
                + " cross join lateral (values (u.role), (case when u.role = 'APPROVER' then 'OPERATOR' end)) as g (role)"
                + " where u.user_id = ? and u.enabled and g.role is not null",
        hashAlgorithm = Pbkdf2PasswordHash.class)
@DeclareRoles({"OPERATOR", "APPROVER", "API_CLIENT"})
@ApplicationScoped
public class IdentityStoreConfig {
}
