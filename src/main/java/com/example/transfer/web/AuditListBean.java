package com.example.transfer.web;

import com.example.transfer.common.AuditAction;
import com.example.transfer.domain.AuditLog;
import com.example.transfer.service.AuditQueryService;
import com.example.transfer.service.Page;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Arrays;

/** SC12 監査ログ。新しい順、50 件ごと。 */
@Named
@ViewScoped
public class AuditListBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    AuditQueryService auditQueryService;

    private LocalDate from;
    private LocalDate to;
    private String actor;
    private String action;
    private String targetId;
    private int pageIndex;
    private Page<AuditLog> page;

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
        page = auditQueryService.search(from, to, actor, action, targetId, pageIndex);
        pageIndex = page.page();
    }

    public AuditAction[] getActions() {
        return AuditAction.values();
    }

    public String actionLabel(String action) {
        return Arrays.stream(AuditAction.values()).filter(a -> a.name().equals(action)).findFirst()
                .map(AuditAction::label).orElse(action);
    }

    public LocalDate getFrom() {
        return from;
    }

    public void setFrom(LocalDate from) {
        this.from = from;
    }

    public LocalDate getTo() {
        return to;
    }

    public void setTo(LocalDate to) {
        this.to = to;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public Page<AuditLog> getPage() {
        return page;
    }
}
