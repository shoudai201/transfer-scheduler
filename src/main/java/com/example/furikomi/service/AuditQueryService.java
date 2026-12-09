package com.example.furikomi.service;

import com.example.furikomi.common.SystemClock;
import com.example.furikomi.domain.AuditLog;
import com.example.furikomi.repository.AuditLogRepository;
import com.example.furikomi.repository.AuditLogRepository.Criteria;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;

/** 監査ログの照会（SC12）。新しい順、50 件ごと。 */
@Stateless
public class AuditQueryService {

    public static final int PAGE_SIZE = 50;

    @Inject
    AuditLogRepository repository;

    public AuditQueryService() {
    }

    public AuditQueryService(AuditLogRepository repository) {
        this.repository = repository;
    }

    /**
     * @param from 期間の開始日（その日の 0:00 以降）
     * @param to   期間の終了日（その日の終わりまで）
     * @param page 0 始まり
     */
    public Page<AuditLog> search(LocalDate from, LocalDate to, String actor, String action, String targetId, int page) {
        Criteria c = new Criteria(
                from == null ? null : from.atStartOfDay(SystemClock.ZONE).toOffsetDateTime(),
                to == null ? null : to.plusDays(1).atStartOfDay(SystemClock.ZONE).toOffsetDateTime(),
                blankToNull(actor), blankToNull(action), blankToNull(targetId));
        long total = repository.count(c);
        int safePage = Math.max(0, Math.min(page, (int) Math.max(0, (total - 1) / PAGE_SIZE)));
        List<AuditLog> items = repository.search(c, safePage * PAGE_SIZE, PAGE_SIZE);
        return new Page<>(items, total, safePage, PAGE_SIZE);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
