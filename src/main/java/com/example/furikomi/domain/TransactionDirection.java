package com.example.furikomi.domain;

/** 取引の区分。 */
public enum TransactionDirection {
    DEPOSIT("入金"),
    WITHDRAWAL("出金");

    private final String label;

    TransactionDirection(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
