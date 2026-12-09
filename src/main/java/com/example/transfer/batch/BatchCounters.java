package com.example.transfer.batch;

import java.time.LocalDate;

/**
 * ジョブ 1 回分の集計。JobContext の transient user data に置き、ステップ間で共有する。
 */
public class BatchCounters {

    private final long runId;
    private final LocalDate processDate;
    private final String startedBy;
    private boolean skipped;
    private int target;
    private int success;
    private int failure;
    private int expired;

    public BatchCounters(long runId, LocalDate processDate, String startedBy) {
        this.runId = runId;
        this.processDate = processDate;
        this.startedBy = startedBy;
    }

    public long runId() {
        return runId;
    }

    public LocalDate processDate() {
        return processDate;
    }

    public String startedBy() {
        return startedBy;
    }

    public boolean skipped() {
        return skipped;
    }

    public void markSkipped() {
        this.skipped = true;
    }

    public synchronized void addTarget(int n) {
        target += n;
    }

    public synchronized void addSuccess() {
        success++;
    }

    public synchronized void addFailure() {
        failure++;
    }

    public synchronized void addExpired(int n) {
        expired += n;
    }

    public synchronized int target() {
        return target;
    }

    public synchronized int success() {
        return success;
    }

    public synchronized int failure() {
        return failure;
    }

    public synchronized int expired() {
        return expired;
    }
}
