package com.example.furikomi.batch;

import com.example.furikomi.service.TransferExecutionService;
import com.example.furikomi.service.TransferExecutionService.Result;
import jakarta.batch.api.chunk.AbstractItemWriter;
import jakarta.batch.runtime.context.JobContext;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.util.List;

/**
 * ステップ executeTransfers の Writer: 予約を 1 件ずつ実行する。
 * 実行は 1 件ごとに独立したトランザクションで行われ、1 件の失敗で他を巻き戻さない。
 */
@Dependent
@Named("transferExecutionWriter")
public class TransferExecutionWriter extends AbstractItemWriter {

    @Inject
    JobContext jobContext;

    @Inject
    TransferExecutionService executionService;

    @Override
    public void writeItems(List<Object> items) {
        BatchCounters counters = JobSupport.counters(jobContext);
        for (Object item : items) {
            Result result = executionService.execute((Long) item, counters.processDate());
            switch (result.outcome()) {
                case EXECUTED -> counters.addSuccess();
                case FAILED -> counters.addFailure();
                case SKIPPED -> {
                    // 他の実行で処理済み等。件数には数えない
                }
            }
        }
    }
}
