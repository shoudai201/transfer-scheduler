package com.example.transfer.repository;

import com.example.transfer.domain.AuditLog;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class AuditLogRepository extends JpaRepository {

    /** 監査ログの検索条件。null の項目は条件にしない。期間は from 以上 to 未満。 */
    public record Criteria(OffsetDateTime from, OffsetDateTime toExclusive, String actor, String action,
                           String targetId) {
    }

    protected AuditLogRepository() {
    }

    public AuditLogRepository(EntityManager em) {
        super(em);
    }

    public void persist(AuditLog log) {
        em.persist(log);
    }

    public List<AuditLog> search(Criteria c, int offset, int limit) {
        Map<String, Object> params = new HashMap<>();
        TypedQuery<AuditLog> q = em.createQuery("select l from AuditLog l where 1 = 1" + where(c, params)
                + " order by l.occurredAt desc, l.auditId desc", AuditLog.class);
        params.forEach(q::setParameter);
        return q.setFirstResult(offset).setMaxResults(limit).getResultList();
    }

    public long count(Criteria c) {
        Map<String, Object> params = new HashMap<>();
        TypedQuery<Long> q = em.createQuery("select count(l) from AuditLog l where 1 = 1" + where(c, params), Long.class);
        params.forEach(q::setParameter);
        return q.getSingleResult();
    }

    private static String where(Criteria c, Map<String, Object> params) {
        List<String> conds = new ArrayList<>();
        if (c.from() != null) {
            conds.add("l.occurredAt >= :from");
            params.put("from", c.from());
        }
        if (c.toExclusive() != null) {
            conds.add("l.occurredAt < :to");
            params.put("to", c.toExclusive());
        }
        if (c.actor() != null) {
            conds.add("l.actor = :actor");
            params.put("actor", c.actor());
        }
        if (c.action() != null) {
            conds.add("l.action = :action");
            params.put("action", c.action());
        }
        if (c.targetId() != null) {
            conds.add("l.targetId = :target");
            params.put("target", c.targetId());
        }
        return conds.isEmpty() ? "" : " and " + String.join(" and ", conds);
    }

    /** 対象 ID・操作種別で絞った履歴（古い順）。 */
    public List<AuditLog> findByTarget(String targetId, List<String> actions) {
        return em.createQuery("""
                        select l from AuditLog l where l.targetId = :target and l.action in :actions
                         order by l.occurredAt, l.auditId""", AuditLog.class)
                .setParameter("target", targetId)
                .setParameter("actions", actions)
                .getResultList();
    }
}
