package com.example.transfer.batch;

import com.example.transfer.service.TransferExecutionService;
import jakarta.batch.api.chunk.AbstractItemReader;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.util.List;

/** ステップ executeTransfers の Reader: 処理日の承認済予約の ID を予約ID 昇順で返す。 */
@Dependent
@Named("approvedTransferReader")
public class ApprovedTransferReader extends AbstractItemReader {

    @Inject
    JobContext jobContext;

    @Inject
    TransferExecutionService executionService;

    private List<Long> ids;
    private int index;

    @Override
    public void open(Serializable checkpoint) {
        ids = executionService.findExecutableIds(JobSupport.processDate(jobContext));
        index = checkpoint == null ? 0 : (Integer) checkpoint;
        if (checkpoint == null) {
            JobSupport.counters(jobContext).addTarget(ids.size());
        }
    }

    @Override
    public Object readItem() {
        return index < ids.size() ? ids.get(index++) : null;
    }

    @Override
    public Serializable checkpointInfo() {
        return index;
    }
}
