package com.example.transfer.service;

import com.example.transfer.common.AuditAction;
import com.example.transfer.common.AuditLogger;
import com.example.transfer.common.BusinessCalendarService;
import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;
import com.example.transfer.common.SystemClock;
import com.example.transfer.domain.BatchRunHistory;
import com.example.transfer.repository.BatchRunHistoryRepository;
import jakarta.batch.runtime.BatchRuntime;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;
import java.util.Properties;

/** 夜間振込実行バッチの起動と実行履歴（SPEC 9章、SC13）。 */
@Stateless
public class BatchService {

    public static final String JOB_NAME = "transferExecutionJob";
    public static final String PARAM_PROCESS_DATE = "processDate";
    public static final String PARAM_STARTED_BY = "startedBy";

    @Inject
    BatchRunHistoryRepository historyRepository;
    @Inject
    BusinessCalendarService calendar;
    @Inject
    AuditLogger auditLogger;
    @Inject
    SystemClock clock;

    /** ジョブを起動し、実行 ID を返す（非同期に実行される）。 */
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public long start(LocalDate processDate, String startedBy) {
        if (processDate == null) {
            throw BusinessException.ofField("processDate", MessageId.BATCH_PROCESS_DATE_REQUIRED);
        }
        Properties params = new Properties();
        params.setProperty(PARAM_PROCESS_DATE, processDate.toString());
        params.setProperty(PARAM_STARTED_BY, startedBy);
        return BatchRuntime.getJobOperator().start(JOB_NAME, params);
    }

    public boolean isBusinessDay(LocalDate date) {
        return calendar.isBusinessDay(date);
    }

    /** 実行履歴を「開始」で記録し、run_id を返す。 */
    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public long recordStart(LocalDate processDate) {
        BatchRunHistory h = new BatchRunHistory(JOB_NAME, processDate, clock.now());
        historyRepository.persist(h);
        historyRepository.flush();
        return h.getRunId();
    }

    /** 実行履歴に結果を記録する。 */
    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void recordFinish(long runId, int target, int success, int failure, int expired, String status,
                             String startedBy) {
        BatchRunHistory h = historyRepository.find(runId).orElseThrow();
        h.finish(clock.now(), target, success, failure, status);
        auditLogger.record(startedBy == null ? "SYSTEM" : startedBy, AuditAction.BATCH_RUN, "RUN-" + runId,
                AuditLogger.detail("processDate", h.getProcessDate().toString(), "status", status,
                        "target", target, "success", success, "failure", failure, "expired", expired));
    }

    public List<BatchRunHistory> recentRuns() {
        return historyRepository.findRecent(20);
    }
}
