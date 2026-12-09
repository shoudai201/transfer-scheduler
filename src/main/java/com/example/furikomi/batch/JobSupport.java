package com.example.furikomi.batch;

import com.example.furikomi.service.BatchService;
import jakarta.batch.runtime.context.JobContext;

import java.time.LocalDate;

/** ジョブ内の共通処理。 */
final class JobSupport {

    private JobSupport() {
    }

    static LocalDate processDate(JobContext jobContext) {
        return LocalDate.parse(jobContext.getProperties().getProperty(BatchService.PARAM_PROCESS_DATE));
    }

    static String startedBy(JobContext jobContext) {
        return jobContext.getProperties().getProperty(BatchService.PARAM_STARTED_BY, "SYSTEM");
    }

    static BatchCounters counters(JobContext jobContext) {
        return (BatchCounters) jobContext.getTransientUserData();
    }
}
