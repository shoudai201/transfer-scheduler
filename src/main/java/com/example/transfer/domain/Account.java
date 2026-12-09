package com.example.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * 当行の口座。残高の更新は {@link #version} による楽観ロックで行う（SPEC 5.5）。
 */
@Entity
@Table(name = "account")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "account_id")
    private Long accountId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Column(name = "branch_code", length = 3, nullable = false)
    private String branchCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false)
    private AccountType accountType;

    @Column(name = "account_number", length = 7, nullable = false)
    private String accountNumber;

    @Column(name = "holder_name_kana", nullable = false)
    private String holderNameKana;

    @Column(name = "balance", nullable = false)
    private long balance;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AccountStatus status;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    protected Account() {
    }

    public Account(Customer customer, String branchCode, AccountType accountType, String accountNumber,
                   String holderNameKana, long balance, AccountStatus status) {
        this.customer = customer;
        this.branchCode = branchCode;
        this.accountType = accountType;
        this.accountNumber = accountNumber;
        this.holderNameKana = holderNameKana;
        this.balance = balance;
        this.status = status;
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    /** 出金する。残高不足は呼び出し側で判定済みであること。 */
    public void withdraw(long amount) {
        if (amount < 0 || amount > balance) {
            throw new IllegalStateException("残高を超える出金はできません");
        }
        balance -= amount;
    }

    public void deposit(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("入金額が負です");
        }
        balance += amount;
    }

    /** 表示用の口座表記（店番-科目-口座番号）。 */
    public String displayNumber() {
        return branchCode + "-" + accountType.label() + "-" + accountNumber;
    }

    public Long getAccountId() {
        return accountId;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getBranchCode() {
        return branchCode;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getHolderNameKana() {
        return holderNameKana;
    }

    public long getBalance() {
        return balance;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public int getVersion() {
        return version;
    }
}
