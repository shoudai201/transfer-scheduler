package com.example.transfer.domain;

/** 手数料の区分（SPEC 5.1）。 */
public enum FeeCategory {
    SAME_BRANCH("自行・同一支店宛て"),
    OWN_BANK_OTHER_BRANCH("自行・他支店宛て"),
    OTHER_BANK("他行宛て");

    private final String label;

    FeeCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
