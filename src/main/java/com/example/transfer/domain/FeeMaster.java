package com.example.transfer.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** 手数料マスタ。金額が min_amount 以上 max_amount 以下（max_amount が null なら上限なし）に適用する。 */
@Entity
@Table(name = "fee_master")
public class FeeMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "fee_id")
    private Long feeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false)
    private FeeCategory category;

    @Column(name = "min_amount", nullable = false)
    private long minAmount;

    @Column(name = "max_amount")
    private Long maxAmount;

    @Column(name = "fee", nullable = false)
    private long fee;

    @Column(name = "valid_from", nullable = false)
    private LocalDate validFrom;

    protected FeeMaster() {
    }

    public FeeMaster(FeeCategory category, long minAmount, Long maxAmount, long fee, LocalDate validFrom) {
        this.category = category;
        this.minAmount = minAmount;
        this.maxAmount = maxAmount;
        this.fee = fee;
        this.validFrom = validFrom;
    }

    /** この行が金額に当てはまるか。 */
    public boolean covers(long amount) {
        return amount >= minAmount && (maxAmount == null || amount <= maxAmount);
    }

    public Long getFeeId() {
        return feeId;
    }

    public FeeCategory getCategory() {
        return category;
    }

    public long getMinAmount() {
        return minAmount;
    }

    public Long getMaxAmount() {
        return maxAmount;
    }

    public long getFee() {
        return fee;
    }

    public LocalDate getValidFrom() {
        return validFrom;
    }
}
