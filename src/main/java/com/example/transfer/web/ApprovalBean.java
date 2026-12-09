package com.example.transfer.web;

import com.example.transfer.service.TransferQueryService;
import com.example.transfer.service.TransferView;
import com.example.transfer.service.TransferWorkflowService;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** SC10 承認待ち一覧（承認・差戻し）。 */
@Named
@ViewScoped
public class ApprovalBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    TransferQueryService transferQueryService;
    @Inject
    TransferWorkflowService workflowService;
    @Inject
    CurrentUser currentUser;

    private List<TransferView> pending;
    private final Map<Long, String> reasons = new HashMap<>();

    public void init() {
        if (pending == null) {
            load();
        }
    }

    private void load() {
        pending = transferQueryService.findPendingApproval();
    }

    public boolean canApprove(TransferView t) {
        return workflowService.canApprove(t, currentUser.operator());
    }

    public void approve(TransferView t) {
        try {
            workflowService.approve(t.id(), t.version(), currentUser.operator());
            FacesSupport.info("I-TRF-002", t.id());
            reasons.remove(t.id());
        } catch (RuntimeException e) {
            FacesSupport.handle(e, null);
        }
        load();
    }

    public void reject(TransferView t) {
        try {
            workflowService.reject(t.id(), t.version(), reasons.get(t.id()), currentUser.operator());
            FacesSupport.info("I-TRF-003", t.id());
            reasons.remove(t.id());
        } catch (RuntimeException e) {
            FacesSupport.handle(e, null);
        }
        load();
    }

    public List<TransferView> getPending() {
        return pending;
    }

    public Map<Long, String> getReasons() {
        return reasons;
    }
}
