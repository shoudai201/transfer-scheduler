package com.example.transfer.domain;

/** 預金科目。 */
public enum AccountType {
    ORDINARY("普通"),
    CURRENT("当座");

    private final String label;

    AccountType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
