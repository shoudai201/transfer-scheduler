package com.example.transfer.service;

import com.example.transfer.common.BusinessCalendarService;
import com.example.transfer.common.BusinessException.Violation;
import com.example.transfer.common.MessageId;
import com.example.transfer.domain.AccountType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** SPEC 5.2〜5.4 の入力チェック。 */
class TransferInputValidatorTest {

    /** 2026-12-09（水）を登録日とする。土日は非営業日。 */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);

    private final BusinessCalendarService calendar = mock(BusinessCalendarService.class);
    private final TransferInputValidator validator = new TransferInputValidator(calendar);

    {
        when(calendar.isBusinessDay(any())).thenAnswer(inv -> ((LocalDate) inv.getArgument(0)).getDayOfWeek().getValue() < 6);
        when(calendar.nextBusinessDay(any())).thenAnswer(inv -> {
            LocalDate d = ((LocalDate) inv.getArgument(0)).plusDays(1);
            while (d.getDayOfWeek().getValue() >= 6) {
                d = d.plusDays(1);
            }
            return d;
        });
    }

    private static TransferInput input(String holder, Long amount, LocalDate date) {
        return new TransferInput(1L, "9102", "210", AccountType.ORDINARY, "1234567", holder, amount, date, null);
    }

    private List<MessageId> errors(TransferInput in) {
        return validator.validate(in, TODAY).stream().map(Violation::messageId).toList();
    }

    @Test
    void 正しい入力はエラーなし() {
        assertThat(errors(input("ヤマダ　タロウ", 50_000L, TODAY.plusDays(1)))).isEmpty();
    }

    @Test
    void 当日は不可_翌営業日は可() {
        assertThat(errors(input("ヤマダ", 1000L, TODAY))).containsExactly(MessageId.SCHEDULED_DATE_TOO_EARLY);
        assertThat(errors(input("ヤマダ", 1000L, TODAY.minusDays(1)))).containsExactly(MessageId.SCHEDULED_DATE_TOO_EARLY);
        assertThat(errors(input("ヤマダ", 1000L, TODAY.plusDays(1)))).isEmpty();
    }

    @Test
    void 六十日以内は可_六十一日後は不可() {
        // 2026-12-09 + 60 = 2027-02-07（日）なので、60 日以内の最後の営業日 2027-02-05（金）で確認する
        assertThat(errors(input("ヤマダ", 1000L, LocalDate.of(2027, 2, 5)))).isEmpty();
        assertThat(errors(input("ヤマダ", 1000L, TODAY.plusDays(61)))).containsExactly(MessageId.SCHEDULED_DATE_TOO_LATE);
    }

    @Test
    void 非営業日はエラーで翌営業日を提案する() {
        List<Violation> v = validator.validate(input("ヤマダ", 1000L, LocalDate.of(2026, 12, 12)), TODAY);
        assertThat(v).singleElement().satisfies(e -> {
            assertThat(e.messageId()).isEqualTo(MessageId.SCHEDULED_DATE_NOT_BUSINESS_DAY);
            assertThat(e.message()).contains("2026/12/12").contains("2026/12/14");
        });
    }

    @Test
    void 金額は1円以上99999999円以下() {
        assertThat(errors(input("ヤマダ", 0L, TODAY.plusDays(1)))).containsExactly(MessageId.AMOUNT_RANGE);
        assertThat(errors(input("ヤマダ", 1L, TODAY.plusDays(1)))).isEmpty();
        assertThat(errors(input("ヤマダ", 99_999_999L, TODAY.plusDays(1)))).isEmpty();
        assertThat(errors(input("ヤマダ", 100_000_000L, TODAY.plusDays(1)))).containsExactly(MessageId.AMOUNT_RANGE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ヤマダ　タロウ", "カ）ミナトシヨウジ", "ＡＢＣ（カ）", "ヤマダ．タロウ－１２３／", "ヴァーチャル"})
    void 名義に使える文字(String name) {
        assertThat(errors(input(name, 1000L, TODAY.plusDays(1)))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"yamada", "ﾔﾏﾀﾞ", "山田", "やまだ", "ヤマダ タロウ"})
    void 名義に使えない文字(String name) {
        assertThat(errors(input(name, 1000L, TODAY.plusDays(1)))).containsExactly(MessageId.HOLDER_NAME_FORMAT);
    }

    @Test
    void 名義は30文字まで() {
        assertThat(errors(input("ア".repeat(30), 1000L, TODAY.plusDays(1)))).isEmpty();
        assertThat(errors(input("ア".repeat(31), 1000L, TODAY.plusDays(1)))).containsExactly(MessageId.HOLDER_NAME_LENGTH);
    }

    @Test
    void コードと口座番号の形式() {
        TransferInput in = new TransferInput(1L, "910", "21", AccountType.ORDINARY, "123456", "ヤマダ", 1000L,
                TODAY.plusDays(1), null);
        assertThat(errors(in)).containsExactly(MessageId.BANK_CODE_FORMAT, MessageId.BRANCH_CODE_FORMAT,
                MessageId.ACCOUNT_NUMBER_FORMAT);
    }

    @Test
    void 未入力はすべて必須エラー() {
        TransferInput in = new TransferInput(null, null, null, null, null, null, null, null, null);
        assertThat(validator.validate(in, TODAY)).extracting(Violation::field).containsExactly(
                "fromAccount", "toBankCode", "toBranchCode", "toAccountType", "toAccountNumber", "toHolderName",
                "amount", "scheduledDate");
    }

    @Test
    void メモは100文字まで() {
        TransferInput in = new TransferInput(1L, "9102", "210", AccountType.ORDINARY, "1234567", "ヤマダ", 1000L,
                TODAY.plusDays(1), "あ".repeat(101));
        assertThat(errors(in)).containsExactly(MessageId.MEMO_LENGTH);
    }

    @Test
    void 金額の文字列はカンマ区切りを受け付ける() {
        assertThat(TransferInputValidator.parseAmount("1,000,000")).isEqualTo(1_000_000L);
        assertThat(TransferInputValidator.parseAmount(" 30000 ")).isEqualTo(30_000L);
        assertThat(TransferInputValidator.parseAmount("12a")).isNull();
        assertThat(TransferInputValidator.parseAmount("1,00")).isNull();
        assertThat(TransferInputValidator.parseAmount("-100")).isNull();
        assertThat(TransferInputValidator.parseAmount("")).isNull();
    }
}
