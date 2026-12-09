package com.example.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;

/** 支店マスタ（銀行コード＋支店コードで一意）。 */
@Entity
@Table(name = "branch")
public class Branch {

    @Embeddable
    public static class Key implements Serializable {

        private static final long serialVersionUID = 1L;

        @Column(name = "bank_code", length = 4)
        private String bankCode;

        @Column(name = "branch_code", length = 3)
        private String branchCode;

        protected Key() {
        }

        public Key(String bankCode, String branchCode) {
            this.bankCode = bankCode;
            this.branchCode = branchCode;
        }

        public String getBankCode() {
            return bankCode;
        }

        public String getBranchCode() {
            return branchCode;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(bankCode, k.bankCode) && Objects.equals(branchCode, k.branchCode);
        }

        @Override
        public int hashCode() {
            return Objects.hash(bankCode, branchCode);
        }
    }

    @EmbeddedId
    private Key key;

    @Column(name = "branch_name", nullable = false)
    private String branchName;

    @Column(name = "branch_name_kana", nullable = false)
    private String branchNameKana;

    protected Branch() {
    }

    public Branch(String bankCode, String branchCode, String branchName, String branchNameKana) {
        this.key = new Key(bankCode, branchCode);
        this.branchName = branchName;
        this.branchNameKana = branchNameKana;
    }

    public String getBankCode() {
        return key.getBankCode();
    }

    public String getBranchCode() {
        return key.getBranchCode();
    }

    public String getBranchName() {
        return branchName;
    }

    public String getBranchNameKana() {
        return branchNameKana;
    }
}
