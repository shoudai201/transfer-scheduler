package com.example.transfer.batch;

import com.example.transfer.service.BatchService;
import jakarta.batch.api.AbstractBatchlet;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/** 処理日が非営業日なら、以降のステップを行わず正常終了させる（SPEC 9章）。 */
@Dependent
@Named("businessDayCheckBatchlet")
public class BusinessDayCheckBatchlet extends AbstractBatchlet {

    static final String NON_BUSINESS_DAY = "NON_BUSINESS_DAY";
    static final String BUSINESS_DAY = "BUSINESS_DAY";

    @Inject
    JobContext jobContext;

    @Inject
    BatchService batchService;

    @Override
    public String process() {
        if (batchService.isBusinessDay(JobSupport.processDate(jobContext))) {
            return BUSINESS_DAY;
        }
        JobSupport.counters(jobContext).markSkipped();
        return NON_BUSINESS_DAY;
    }
}
