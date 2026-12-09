package com.example.transfer.web;

import com.example.transfer.common.BusinessException;
import com.example.transfer.common.MessageId;
import com.example.transfer.domain.Customer;
import com.example.transfer.service.CustomerQueryService;
import com.example.transfer.service.CustomerQueryService.SearchResult;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.Serializable;
import java.util.List;

/** SC03 顧客検索。 */
@Named
@ViewScoped
public class CustomerSearchBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    CustomerQueryService customerQueryService;

    private String nameKana;
    private String accountNumber;
    private String branchCode;
    private List<Customer> customers;

    public void search() {
        customers = null;
        try {
            SearchResult result = customerQueryService.search(nameKana, accountNumber, branchCode);
            customers = result.customers();
            if (result.tooMany()) {
                FacesSupport.warn(MessageId.SEARCH_TOO_MANY, CustomerQueryService.MAX_CUSTOMERS);
            }
        } catch (BusinessException e) {
            FacesSupport.error(e, "f");
        }
    }

    public String getNameKana() {
        return nameKana;
    }

    public void setNameKana(String nameKana) {
        this.nameKana = nameKana;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getBranchCode() {
        return branchCode;
    }

    public void setBranchCode(String branchCode) {
        this.branchCode = branchCode;
    }

    public List<Customer> getCustomers() {
        return customers;
    }
}
