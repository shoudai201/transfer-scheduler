package com.example.furikomi.web;

import com.example.furikomi.domain.TransferStatus;
import com.example.furikomi.service.Page;
import com.example.furikomi.service.TransferQueryService;
import com.example.furikomi.service.TransferSearchCriteria;
import com.example.furikomi.service.TransferView;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** SC08 振込予約 一覧。実行予定日の昇順、20 件ごと。 */
@Named
@ViewScoped
public class TransferListBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    TransferQueryService transferQueryService;

    /** 選択された状態（列挙名）。 */
    private List<String> statuses = new ArrayList<>();
    private LocalDate scheduledFrom;
    private LocalDate scheduledTo;
    private String fromAccountNumber;
    private String createdBy;
    private int pageIndex;
    private Page<TransferView> page;

    public void init() {
        if (page == null) {
            load();
        }
    }

    public void search() {
        pageIndex = 0;
        load();
    }

    public void next() {
        pageIndex++;
        load();
    }

    public void previous() {
        pageIndex = Math.max(0, pageIndex - 1);
        load();
    }

    private void load() {
        TransferSearchCriteria c = new TransferSearchCriteria(
                statuses.stream().map(TransferStatus::valueOf).toList(), scheduledFrom, scheduledTo,
                fromAccountNumber, createdBy);
        page = transferQueryService.search(c, pageIndex);
        pageIndex = page.page();
    }

    /** 画面で選べる状態（REGISTERED は登録処理中の一時的な状態なので出さない）。 */
    public List<TransferStatus> getSelectableStatuses() {
        return Arrays.stream(TransferStatus.values()).filter(s -> s != TransferStatus.REGISTERED).toList();
    }

    public List<String> getStatuses() {
        return statuses;
    }

    public void setStatuses(List<String> statuses) {
        this.statuses = statuses == null ? new ArrayList<>() : new ArrayList<>(statuses);
    }

    public LocalDate getScheduledFrom() {
        return scheduledFrom;
    }

    public void setScheduledFrom(LocalDate scheduledFrom) {
        this.scheduledFrom = scheduledFrom;
    }

    public LocalDate getScheduledTo() {
        return scheduledTo;
    }

    public void setScheduledTo(LocalDate scheduledTo) {
        this.scheduledTo = scheduledTo;
    }

    public String getFromAccountNumber() {
        return fromAccountNumber;
    }

    public void setFromAccountNumber(String fromAccountNumber) {
        this.fromAccountNumber = fromAccountNumber;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Page<TransferView> getPage() {
        return page;
    }
}
