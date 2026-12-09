package com.example.transfer.service;

import com.example.transfer.domain.Bank;
import com.example.transfer.domain.FeeCategory;
import com.example.transfer.domain.FeeMaster;
import com.example.transfer.repository.MasterRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** SPEC 5.1 手数料表の全区分と境界値（29,999 / 30,000 円）。 */
class FeeCalculatorTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 9);
    private static final LocalDate VALID_FROM = LocalDate.of(2026, 1, 1);

    private final MasterRepository repository = mock(MasterRepository.class);
    private final FeeCalculator calculator = new FeeCalculator(repository);

    {
        stub(FeeCategory.SAME_BRANCH, 0, 0);
        stub(FeeCategory.OWN_BANK_OTHER_BRANCH, 110, 220);
        stub(FeeCategory.OTHER_BANK, 330, 550);
    }

    private void stub(FeeCategory category, long under30000, long over30000) {
        when(repository.findValidFees(eq(category), any())).thenReturn(List.of(
                new FeeMaster(category, 1, 29_999L, under30000, VALID_FROM),
                new FeeMaster(category, 30_000, null, over30000, VALID_FROM)));
    }

    @ParameterizedTest(name = "{0} {1}円 → {2}円")
    @CsvSource({
            "SAME_BRANCH, 1, 0",
            "SAME_BRANCH, 29999, 0",
            "SAME_BRANCH, 30000, 0",
            "SAME_BRANCH, 99999999, 0",
            "OWN_BANK_OTHER_BRANCH, 1, 110",
            "OWN_BANK_OTHER_BRANCH, 29999, 110",
            "OWN_BANK_OTHER_BRANCH, 30000, 220",
            "OWN_BANK_OTHER_BRANCH, 99999999, 220",
            "OTHER_BANK, 1, 330",
            "OTHER_BANK, 29999, 330",
            "OTHER_BANK, 30000, 550",
            "OTHER_BANK, 99999999, 550",
    })
    void 手数料表どおりに計算する(FeeCategory category, long amount, long expectedFee) {
        assertThat(calculator.calculate(category, amount, DATE)).isEqualTo(expectedFee);
    }

    @Test
    void 該当する行がなければ例外() {
        when(repository.findValidFees(eq(FeeCategory.OTHER_BANK), any())).thenReturn(List.of());
        assertThatThrownBy(() -> calculator.calculate(FeeCategory.OTHER_BANK, 1000, DATE))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 区分_他行宛て() {
        Bank other = new Bank("9102", "ヤマテ架空銀行", "ヤマテ", false);
        assertThat(calculator.categorize("001", other, "001")).isEqualTo(FeeCategory.OTHER_BANK);
    }

    @Test
    void 区分_自行の同一支店と他支店() {
        Bank own = new Bank("9101", "みなと架空銀行", "ミナト", true);
        assertThat(calculator.categorize("001", own, "001")).isEqualTo(FeeCategory.SAME_BRANCH);
        assertThat(calculator.categorize("001", own, "002")).isEqualTo(FeeCategory.OWN_BANK_OTHER_BRANCH);
    }
}
