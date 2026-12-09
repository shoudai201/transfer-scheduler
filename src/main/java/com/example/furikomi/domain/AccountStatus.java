package com.example.furikomi.domain;

/** 口座の状態。 */
public enum AccountStatus {
    ACTIVE("有効"),
    CLOSED("解約済");

    private final String label;

    AccountStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
