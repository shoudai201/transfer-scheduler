package com.example.transfer.service;

import com.example.transfer.domain.Bank;
import com.example.transfer.domain.FeeCategory;
import com.example.transfer.domain.FeeMaster;
import com.example.transfer.repository.MasterRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;

/**
 * 振込手数料の計算（SPEC 5.1）。手数料の計算はこのクラスに集約し、他で計算しない。
 * 手数料は FEE_MASTER の「基準日に有効な行」から求める。境界は min_amount 以上・max_amount 以下。
 */
@ApplicationScoped
public class FeeCalculator {

    private MasterRepository masterRepository;

    protected FeeCalculator() {
        // CDI 用
    }

    @Inject
    public FeeCalculator(MasterRepository masterRepository) {
        this.masterRepository = masterRepository;
    }

    /**
     * 手数料区分を決める（DECISIONS.md D31）。
     *
     * @param fromBranchCode 振込元口座の店番
     * @param toBank         振込先銀行
     * @param toBranchCode   振込先支店コード
     */
    public FeeCategory categorize(String fromBranchCode, Bank toBank, String toBranchCode) {
        if (!toBank.isOwnBank()) {
            return FeeCategory.OTHER_BANK;
        }
        return fromBranchCode.equals(toBranchCode) ? FeeCategory.SAME_BRANCH : FeeCategory.OWN_BANK_OTHER_BRANCH;
    }

    /** 基準日（登録日）時点の手数料。 */
    public long calculate(FeeCategory category, long amount, LocalDate baseDate) {
        return select(masterRepository.findValidFees(category, baseDate), category, amount);
    }

    static long select(List<FeeMaster> rules, FeeCategory category, long amount) {
        return rules.stream()
                .filter(r -> r.getCategory() == category && r.covers(amount))
                .findFirst()
                .map(FeeMaster::getFee)
                .orElseThrow(() -> new IllegalStateException(
                        "手数料マスタに該当する行がありません: " + category + " / " + amount));
    }
}
