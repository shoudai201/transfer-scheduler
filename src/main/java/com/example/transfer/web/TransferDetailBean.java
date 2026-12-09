package com.example.transfer.web;

import com.example.transfer.common.BusinessException;
import com.example.transfer.service.TransferQueryService;
import com.example.transfer.service.TransferQueryService.Detail;
import com.example.transfer.service.TransferWorkflowService;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;

/** SC09 振込予約 詳細（取消）。 */
@Named
@ViewScoped
public class TransferDetailBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    TransferQueryService transferQueryService;
    @Inject
    TransferWorkflowService workflowService;
    @Inject
    CurrentUser currentUser;

    private Long id;
    private Detail detail;

    public void load() {
        if (id == null) {
            return;
        }
        try {
            detail = transferQueryService.detail(id);
        } catch (BusinessException e) {
            detail = null;
            FacesSupport.error(e, null);
        }
    }

    public boolean isCancellable() {
        return detail != null && workflowService.canCancel(detail.transfer(), currentUser.operator());
    }

    public String cancel() {
        try {
            workflowService.cancel(id, detail.transfer().version(), currentUser.operator());
        } catch (RuntimeException e) {
            FacesSupport.handle(e, null);
            load();
            return null;
        }
        FacesSupport.info("I-TRF-004", id);
        return "/reservation/detail.xhtml?faces-redirect=true&id=" + id;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Detail getDetail() {
        return detail;
    }
}
