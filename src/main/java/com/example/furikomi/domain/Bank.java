package com.example.furikomi.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 銀行マスタ。 */
@Entity
@Table(name = "bank")
public class Bank {

    @Id
    @Column(name = "bank_code", length = 4)
    private String bankCode;

    @Column(name = "bank_name", nullable = false)
    private String bankName;

    @Column(name = "bank_name_kana", nullable = false)
    private String bankNameKana;

    @Column(name = "is_own_bank", nullable = false)
    private boolean ownBank;

    protected Bank() {
    }

    public Bank(String bankCode, String bankName, String bankNameKana, boolean ownBank) {
        this.bankCode = bankCode;
        this.bankName = bankName;
        this.bankNameKana = bankNameKana;
        this.ownBank = ownBank;
    }

    public String getBankCode() {
        return bankCode;
    }

    public String getBankName() {
        return bankName;
    }

    public String getBankNameKana() {
        return bankNameKana;
    }

    public boolean isOwnBank() {
        return ownBank;
    }
}
