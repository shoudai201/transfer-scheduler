package com.example.transfer.service;

import com.example.transfer.common.AuditAction;
import com.example.transfer.common.AuditLogger;
import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;
import com.example.transfer.common.SystemClock;
import com.example.transfer.domain.AuditLog;
import com.example.transfer.domain.TransferReservation;
import com.example.transfer.domain.TransferStatus;
import com.example.transfer.repository.AuditLogRepository;
import com.example.transfer.repository.BankRepository;
import com.example.transfer.repository.TransferReservationRepository;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.json.JsonValue;

import java.io.Serializable;
import java.io.StringReader;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * 振込予約の照会（一覧・詳細・承認待ち・外部 API）。
 */
@Stateless
public class TransferQueryService {

    public static final int PAGE_SIZE = 20;
    public static final int API_MAX_RESULTS = 100;

    /** 状態履歴の 1 行（監査ログから抽出。SC09）。 */
    public record StatusHistory(OffsetDateTime occurredAt, String actor, String actionLabel, String fromStatus,
                                String toStatus, String note) implements Serializable {
    }

    public record Detail(TransferView transfer, List<StatusHistory> history) implements Serializable {
    }

    @Inject
    TransferReservationRepository reservationRepository;
    @Inject
    BankRepository bankRepository;
    @Inject
    AuditLogRepository auditLogRepository;
    @Inject
    AuditLogger auditLogger;

    public TransferQueryService() {
    }

    /** テスト用。 */
    public TransferQueryService(TransferReservationRepository reservationRepository, BankRepository bankRepository,
                                AuditLogRepository auditLogRepository, AuditLogger auditLogger) {
        this.reservationRepository = reservationRepository;
        this.bankRepository = bankRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditLogger = auditLogger;
    }

    /** 一覧（SC08）。実行予定日の昇順、20 件ごと。page は 0 始まり。 */
    public Page<TransferView> search(TransferSearchCriteria searchCriteria, int page) {
        var criteria = searchCriteria.toRepositoryCriteria();
        long total = reservationRepository.count(criteria);
        int safePage = Math.max(0, Math.min(page, (int) Math.max(0, (total - 1) / PAGE_SIZE)));
        List<TransferView> items = toViews(reservationRepository.search(criteria, safePage * PAGE_SIZE, PAGE_SIZE));
        return new Page<>(items, total, safePage, PAGE_SIZE);
    }

    public Optional<TransferView> find(long id) {
        return reservationRepository.find(id).map(r -> toViews(List.of(r)).get(0));
    }

    /** 詳細（SC09）。状態履歴は監査ログから作る。 */
    public Detail detail(long id) {
        TransferView view = find(id).orElseThrow(() -> new BusinessException(MessageId.TRANSFER_NOT_FOUND));
        List<String> actions = Arrays.stream(AuditAction.values())
                .filter(AuditAction::isTransferStatusChange).map(Enum::name).toList();
        List<StatusHistory> history = auditLogRepository.findByTarget(String.valueOf(id), actions).stream()
                .map(TransferQueryService::toHistory).toList();
        return new Detail(view, history);
    }

    /** 承認待ち一覧（SC10）。 */
    public List<TransferView> findPendingApproval() {
        return toViews(reservationRepository.findPendingApproval());
    }

    /** 口座の未実行予約（SC04）。 */
    public List<TransferView> findUnexecutedByAccount(long accountId) {
        return toViews(reservationRepository.findUnexecutedByAccount(accountId));
    }

    /** 外部 API: 1 件照会。見つからなかった照会も監査ログに残す（例外で巻き戻さないため Optional で返す）。 */
    public Optional<TransferView> findForApi(long id, String clientId) {
        Optional<TransferView> view = find(id);
        auditLogger.record(clientId, AuditAction.API_QUERY, String.valueOf(id),
                AuditLogger.detail("api", "GET /transfers/{id}", "found", view.isPresent()));
        return view;
    }

    /** 外部 API: 検索（最大 100 件）。 */
    public List<TransferView> searchForApi(TransferSearchCriteria criteria, String clientId) {
        List<TransferView> views = toViews(reservationRepository.search(criteria.toRepositoryCriteria(), 0,
                API_MAX_RESULTS));
        auditLogger.record(clientId, AuditAction.API_QUERY, null, AuditLogger.detail(
                "api", "GET /transfers", "statuses", criteria.statuses() == null ? null : criteria.statuses().toString(),
                "from", criteria.scheduledFrom() == null ? null : criteria.scheduledFrom().toString(),
                "to", criteria.scheduledTo() == null ? null : criteria.scheduledTo().toString(),
                "count", views.size()));
        return views;
    }

    private List<TransferView> toViews(List<TransferReservation> list) {
        BankNames names = new BankNames(bankRepository);
        return list.stream()
                .map(r -> TransferView.of(r, names.bankName(r.getToBankCode()),
                        names.branchName(r.getToBankCode(), r.getToBranchCode())))
                .toList();
    }

    static StatusHistory toHistory(AuditLog log) {
        String from = null;
        String to = null;
        String note = null;
        if (log.getDetail() != null) {
            try (JsonReader reader = Json.createReader(new StringReader(log.getDetail()))) {
                JsonObject o = reader.readObject();
                from = statusLabel(o, "fromStatus");
                to = statusLabel(o, "toStatus");
                note = text(o, "reason");
                if (note == null) {
                    note = text(o, "failureCode");
                }
            }
        }
        String actionLabel = Arrays.stream(AuditAction.values()).filter(a -> a.name().equals(log.getAction()))
                .findFirst().map(AuditAction::label).orElse(log.getAction());
        return new StatusHistory(SystemClock.toLocalZone(log.getOccurredAt()), log.getActor(), actionLabel, from, to,
                note);
    }

    private static String statusLabel(JsonObject o, String key) {
        String name = text(o, key);
        if (name == null) {
            return null;
        }
        try {
            return TransferStatus.valueOf(name).label();
        } catch (IllegalArgumentException e) {
            return name;
        }
    }

    private static String text(JsonObject o, String key) {
        JsonValue v = o.get(key);
        return v == null || v.getValueType() != JsonValue.ValueType.STRING ? null : o.getString(key);
    }
}
