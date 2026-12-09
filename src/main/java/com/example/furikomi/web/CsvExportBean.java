package com.example.furikomi.web;

import com.example.furikomi.domain.AccountType;
import com.example.furikomi.service.TransactionCsvService;
import com.example.furikomi.service.TransactionCsvService.CsvFile;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import java.io.IOException;
import java.io.OutputStream;
import java.io.Serializable;
import java.time.LocalDate;

/** SC11 取引明細 CSV 出力。 */
@Named
@ViewScoped
public class CsvExportBean implements Serializable {

    private static final long serialVersionUID = 1L;

    @Inject
    TransactionCsvService csvService;
    @Inject
    CurrentUser currentUser;

    private String branchCode;
    private AccountType accountType = AccountType.ORDINARY;
    private String accountNumber;
    private LocalDate from;
    private LocalDate to;

    public void export() throws IOException {
        CsvFile file;
        try {
            file = csvService.export(branchCode, accountType, accountNumber, from, to, currentUser.operator());
        } catch (RuntimeException e) {
            FacesSupport.handle(e, "f");
            return;
        }
        FacesContext fc = FacesContext.getCurrentInstance();
        ExternalContext ec = fc.getExternalContext();
        ec.responseReset();
        ec.setResponseContentType("text/csv; charset=Windows-31J");
        ec.setResponseContentLength(file.content().length);
        ec.setResponseHeader("Content-Disposition", "attachment; filename=\"" + file.fileName() + "\"");
        try (OutputStream out = ec.getResponseOutputStream()) {
            out.write(file.content());
        }
        fc.responseComplete();
    }

    public AccountType[] getAccountTypes() {
        return AccountType.values();
    }

    public String getBranchCode() {
        return branchCode;
    }

    public void setBranchCode(String branchCode) {
        this.branchCode = branchCode;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public void setAccountType(AccountType accountType) {
        this.accountType = accountType;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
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
}
