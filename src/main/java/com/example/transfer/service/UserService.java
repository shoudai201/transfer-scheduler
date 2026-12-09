package com.example.transfer.service;

import com.example.transfer.common.AuditAction;
import com.example.transfer.common.AuditLogger;
import com.example.transfer.domain.AppUser;
import com.example.transfer.repository.MasterRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.util.List;

/** 利用者情報とログインの記録。 */
@Stateless
public class UserService {

    @Inject
    MasterRepository masterRepository;
    @Inject
    AuditLogger auditLogger;

    public String displayName(String userId) {
        return masterRepository.findUser(userId).map(AppUser::getName).orElse(userId);
    }

    public List<AppUser> findUsers() {
        return masterRepository.findUsers();
    }

    public void recordLoginSucceeded(String userId) {
        auditLogger.record(userId, AuditAction.LOGIN, userId, null);
    }

    /** ログイン失敗は業務処理がないため別トランザクションで記録する（SPEC 10章）。 */
    public void recordLoginFailed(String userId) {
        String actor = userId == null || userId.isBlank() ? "(未入力)" : truncate(userId.strip(), 30);
        auditLogger.recordInNewTransaction(actor, AuditAction.LOGIN_FAILED, actor, null);
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
