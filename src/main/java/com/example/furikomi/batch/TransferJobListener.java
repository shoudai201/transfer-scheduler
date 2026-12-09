package com.example.furikomi.batch;

import com.example.furikomi.domain.BatchRunHistory;
import com.example.furikomi.service.BatchService;
import jakarta.batch.api.listener.JobListener;
import jakarta.batch.runtime.BatchStatus;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/** 実行履歴（BATCH_RUN_HISTORY）の開始・終了を記録する。 */
@Dependent
@Named("transferJobListener")
public class TransferJobListener implements JobListener {

    @Inject
    JobContext jobContext;

    @Inject
    BatchService batchService;

    @Override
    public void beforeJob() {
        var date = JobSupport.processDate(jobContext);
        long runId = batchService.recordStart(date);
        jobContext.setTransientUserData(new BatchCounters(runId, date, JobSupport.startedBy(jobContext)));
    }

    @Override
    public void afterJob() {
        BatchCounters c = JobSupport.counters(jobContext);
        if (c == null) {
            return;
        }
        String status;
        if (jobContext.getBatchStatus() == BatchStatus.FAILED || jobContext.getBatchStatus() == BatchStatus.STOPPING) {
            status = BatchRunHistory.STATUS_FAILED;
        } else if (c.skipped()) {
            status = BatchRunHistory.STATUS_SKIPPED;
        } else {
            status = BatchRunHistory.STATUS_COMPLETED;
        }
        batchService.recordFinish(c.runId(), c.target(), c.success(), c.failure(), c.expired(), status, c.startedBy());
    }
}
