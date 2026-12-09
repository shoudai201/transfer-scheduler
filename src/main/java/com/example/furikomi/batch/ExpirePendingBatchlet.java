package com.example.furikomi.batch;

import com.example.furikomi.service.TransferExecutionService;
import jakarta.batch.api.AbstractBatchlet;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/** ステップ expirePending: 承認期限切れの予約を取り消す。 */
@Dependent
@Named("expirePendingBatchlet")
public class ExpirePendingBatchlet extends AbstractBatchlet {

    @Inject
    JobContext jobContext;

    @Inject
    TransferExecutionService executionService;

    @Override
    public String process() {
        int expired = executionService.expirePending(JobSupport.processDate(jobContext));
        JobSupport.counters(jobContext).addExpired(expired);
        return "COMPLETED";
    }
}
