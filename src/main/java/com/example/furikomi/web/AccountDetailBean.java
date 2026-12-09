package com.example.furikomi.web;

import com.example.furikomi.common.BusinessException;
import com.example.furikomi.service.CustomerQueryService;
import com.example.furikomi.service.CustomerQueryService.AccountDetail;
import com.example.furikomi.service.TransferQueryService;
import com.example.furikomi.service.TransferView;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.util.List;

/** SC04 口座詳細（?no=口座ID。DECISIONS.md D30）。 */
@Named
@ViewScoped
public class AccountDetailBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    CustomerQueryService customerQueryService;

    @Inject
    TransferQueryService transferQueryService;

    private Long accountId;
    private AccountDetail detail;
    private List<TransferView> unexecuted;

    public void load() {
        if (accountId == null) {
            return;
        }
        try {
            detail = customerQueryService.accountDetail(accountId);
            unexecuted = transferQueryService.findUnexecutedByAccount(accountId);
        } catch (BusinessException e) {
            FacesSupport.error(e, null);
        }
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public AccountDetail getDetail() {
        return detail;
    }

    public List<TransferView> getUnexecuted() {
        return unexecuted;
    }
}
