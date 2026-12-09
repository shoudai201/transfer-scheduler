package com.example.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** バッチ実行履歴。 */
@Entity
@Table(name = "batch_run_history")
public class BatchRunHistory {

    public static final String STATUS_STARTED = "STARTED";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_SKIPPED = "SKIPPED";
    public static final String STATUS_FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "run_id")
    private Long runId;

    @Column(name = "job_name", nullable = false)
    private String jobName;

    @Column(name = "process_date", nullable = false)
    private LocalDate processDate;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "ended_at")
    private OffsetDateTime endedAt;

    @Column(name = "target_count", nullable = false)
    private int targetCount;

    @Column(name = "success_count", nullable = false)
    private int successCount;

    @Column(name = "failure_count", nullable = false)
    private int failureCount;

    @Column(name = "status", nullable = false)
    private String status;

    protected BatchRunHistory() {
    }

    public BatchRunHistory(String jobName, LocalDate processDate, OffsetDateTime startedAt) {
        this.jobName = jobName;
        this.processDate = processDate;
        this.startedAt = startedAt;
        this.status = STATUS_STARTED;
    }

    public void finish(OffsetDateTime endedAt, int targetCount, int successCount, int failureCount, String status) {
        this.endedAt = endedAt;
        this.targetCount = targetCount;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.status = status;
    }

    public Long getRunId() {
        return runId;
    }

    public String getJobName() {
        return jobName;
    }

    public LocalDate getProcessDate() {
        return processDate;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public OffsetDateTime getEndedAt() {
        return endedAt;
    }

    public int getTargetCount() {
        return targetCount;
    }

    public int getSuccessCount() {
        return successCount;
    }

    public int getFailureCount() {
        return failureCount;
    }

    public String getStatus() {
        return status;
    }
}
