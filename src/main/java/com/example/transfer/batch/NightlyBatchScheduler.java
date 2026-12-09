package com.example.transfer.batch;

import com.example.transfer.common.SystemClock;
import com.example.transfer.service.BatchService;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;

/** 毎日 22:00（Asia/Tokyo）に当日を処理日として夜間バッチを起動する（DECISIONS.md D38）。 */
@Singleton
public class NightlyBatchScheduler {

    @Inject
    BatchService batchService;

    @Inject
    SystemClock clock;

    @Schedule(hour = "22", minute = "0", timezone = "Asia/Tokyo", persistent = false)
    public void runNightly() {
        batchService.start(clock.today(), "SYSTEM");
    }
}
