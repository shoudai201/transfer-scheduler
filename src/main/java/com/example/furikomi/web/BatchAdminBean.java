package com.example.furikomi.web;

import com.example.furikomi.common.SystemClock;
import com.example.furikomi.domain.BatchRunHistory;
import com.example.furikomi.service.BatchService;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/** SC13 バッチ手動実行。 */
@Named
@ViewScoped
public class BatchAdminBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    BatchService batchService;
    @Inject
    CurrentUser currentUser;
    @Inject
    SystemClock clock;

    private LocalDate processDate;
    private List<BatchRunHistory> runs;

    public void init() {
        if (processDate == null) {
            processDate = clock.today();
        }
        refresh();
    }

    public void start() {
        try {
            long executionId = batchService.start(processDate, currentUser.getUserId());
            FacesSupport.info("I-BAT-001", executionId);
        } catch (RuntimeException e) {
            FacesSupport.handle(e, "f");
        }
        refresh();
    }

    public void refresh() {
        runs = batchService.recentRuns();
    }

    public LocalDate getProcessDate() {
        return processDate;
    }

    public void setProcessDate(LocalDate processDate) {
        this.processDate = processDate;
    }

    public List<BatchRunHistory> getRuns() {
        return runs;
    }
}
