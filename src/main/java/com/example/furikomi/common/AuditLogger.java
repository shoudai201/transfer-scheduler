package com.example.furikomi.common;

import com.example.furikomi.domain.AuditLog;
import com.example.furikomi.repository.AuditLogRepository;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonObjectBuilder;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 監査ログの記録（SPEC 10章）。業務処理と同じトランザクションで記録する。
 * ただしログイン失敗は業務処理がないため、別トランザクション（{@link #recordInNewTransaction}）で記録する。
 * detail に口座番号を入れるときは {@link Masking#accountNumber(String)} でマスクしてから渡すこと。
 */
@Stateless
public class AuditLogger {

    @Inject
    AuditLogRepository repository;

    @Inject
    SystemClock clock;

    public AuditLogger() {
        // EJB 用
    }

    /** テスト用。 */
    public AuditLogger(AuditLogRepository repository, SystemClock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public void record(String actor, AuditAction action, String targetId, Map<String, ?> detail) {
        repository.persist(new AuditLog(clock.now(), actor, action.name(), targetId, toJson(detail)));
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void recordInNewTransaction(String actor, AuditAction action, String targetId, Map<String, ?> detail) {
        record(actor, action, targetId, detail);
    }

    /** 順序を保つ detail 用の Map を作る（null 値も入れられる）。 */
    public static Map<String, Object> detail(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }

    static String toJson(Map<String, ?> detail) {
        if (detail == null || detail.isEmpty()) {
            return null;
        }
        JsonObjectBuilder b = Json.createObjectBuilder();
        detail.forEach((k, v) -> {
            if (v == null) {
                b.addNull(k);
            } else if (v instanceof Long || v instanceof Integer) {
                b.add(k, ((Number) v).longValue());
            } else if (v instanceof Boolean bool) {
                b.add(k, bool);
            } else {
                b.add(k, String.valueOf(v));
            }
        });
        return b.build().toString();
    }
}
