package com.example.transfer.service;

import com.example.transfer.common.BusinessCalendarService;
import com.example.transfer.common.BusinessException.Violation;
import com.example.transfer.common.MessageId;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 振込予約の入力値の形式チェック（SPEC 5.2〜5.4、SC05）。DB を見るチェックは {@link TransferRegistrationService}。
 * 違反は項目名付きで全件返す（画面上部にまとめて出し、該当項目を赤枠にするため）。
 */
@ApplicationScoped
public class TransferInputValidator {

    public static final long MIN_AMOUNT = 1L;
    public static final long MAX_AMOUNT = 99_999_999L;
    public static final int MAX_HOLDER_NAME_LENGTH = 30;
    public static final int MAX_MEMO_LENGTH = 100;
    public static final int MAX_DAYS_AHEAD = 60;

    // 項目名（画面のコンポーネント ID と一致させる）
    public static final String F_FROM_ACCOUNT = "fromAccount";
    public static final String F_BANK = "toBankCode";
    public static final String F_BRANCH = "toBranchCode";
    public static final String F_ACCOUNT_TYPE = "toAccountType";
    public static final String F_ACCOUNT_NUMBER = "toAccountNumber";
    public static final String F_HOLDER_NAME = "toHolderName";
    public static final String F_AMOUNT = "amount";
    public static final String F_SCHEDULED_DATE = "scheduledDate";
    public static final String F_MEMO = "memo";

    private static final Pattern BANK_CODE = Pattern.compile("\\d{4}");
    private static final Pattern BRANCH_CODE = Pattern.compile("\\d{3}");
    private static final Pattern ACCOUNT_NUMBER = Pattern.compile("\\d{7}");
    private static final Pattern AMOUNT_TEXT = Pattern.compile("\\d{1,3}(,\\d{3})*|\\d+");
    /** 全角カタカナ（長音記号を含む）・全角英数字・全角スペース・（）．－／ */
    private static final Pattern HOLDER_NAME = Pattern.compile(
            "[\\u30A1-\\u30F6\\u30FC\\uFF21-\\uFF3A\\uFF41-\\uFF5A\\uFF10-\\uFF19\\u3000\\uFF08\\uFF09\\uFF0E\\uFF0D\\uFF0F]+");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private BusinessCalendarService calendar;

    protected TransferInputValidator() {
        // CDI 用
    }

    @Inject
    public TransferInputValidator(BusinessCalendarService calendar) {
        this.calendar = calendar;
    }

    /**
     * 金額の文字列（カンマ可）を数値にする。数字とカンマ以外を含む・桁区切りが不正なら null。
     */
    public static Long parseAmount(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip();
        if (t.isEmpty() || !AMOUNT_TEXT.matcher(t).matches()) {
            return null;
        }
        String digits = t.replace(",", "");
        if (digits.length() > 12) {
            return Long.MAX_VALUE; // 範囲外として扱わせる
        }
        return Long.parseLong(digits);
    }

    public List<Violation> validate(TransferInput in, LocalDate today) {
        List<Violation> v = new ArrayList<>();
        if (in.fromAccountId() == null) {
            v.add(new Violation(F_FROM_ACCOUNT, MessageId.REQUIRED, "振込元口座"));
        }
        checkCode(v, F_BANK, "振込先銀行", in.toBankCode(), BANK_CODE, MessageId.BANK_CODE_FORMAT);
        checkCode(v, F_BRANCH, "振込先支店", in.toBranchCode(), BRANCH_CODE, MessageId.BRANCH_CODE_FORMAT);
        if (in.toAccountType() == null) {
            v.add(new Violation(F_ACCOUNT_TYPE, MessageId.ACCOUNT_TYPE_REQUIRED));
        }
        checkCode(v, F_ACCOUNT_NUMBER, "口座番号", in.toAccountNumber(), ACCOUNT_NUMBER, MessageId.ACCOUNT_NUMBER_FORMAT);
        checkHolderName(v, in.toHolderName());
        checkAmount(v, in.amount());
        checkScheduledDate(v, in.scheduledDate(), today);
        if (in.memo() != null && in.memo().codePointCount(0, in.memo().length()) > MAX_MEMO_LENGTH) {
            v.add(new Violation(F_MEMO, MessageId.MEMO_LENGTH, MAX_MEMO_LENGTH));
        }
        return v;
    }

    private static void checkCode(List<Violation> v, String field, String label, String value, Pattern pattern,
                                  MessageId formatError) {
        if (isBlank(value)) {
            v.add(new Violation(field, MessageId.REQUIRED, label));
        } else if (!pattern.matcher(value).matches()) {
            v.add(new Violation(field, formatError));
        }
    }

    private static void checkHolderName(List<Violation> v, String name) {
        if (isBlank(name)) {
            v.add(new Violation(F_HOLDER_NAME, MessageId.REQUIRED, "受取人名義"));
            return;
        }
        if (name.codePointCount(0, name.length()) > MAX_HOLDER_NAME_LENGTH) {
            v.add(new Violation(F_HOLDER_NAME, MessageId.HOLDER_NAME_LENGTH, MAX_HOLDER_NAME_LENGTH));
        }
        if (!HOLDER_NAME.matcher(name).matches()) {
            v.add(new Violation(F_HOLDER_NAME, MessageId.HOLDER_NAME_FORMAT));
        }
    }

    private static void checkAmount(List<Violation> v, Long amount) {
        if (amount == null) {
            v.add(new Violation(F_AMOUNT, MessageId.REQUIRED, "金額"));
        } else if (amount < MIN_AMOUNT || amount > MAX_AMOUNT) {
            v.add(new Violation(F_AMOUNT, MessageId.AMOUNT_RANGE));
        }
    }

    private void checkScheduledDate(List<Violation> v, LocalDate date, LocalDate today) {
        if (date == null) {
            v.add(new Violation(F_SCHEDULED_DATE, MessageId.REQUIRED, "実行予定日"));
        } else if (!date.isAfter(today)) {
            v.add(new Violation(F_SCHEDULED_DATE, MessageId.SCHEDULED_DATE_TOO_EARLY));
        } else if (date.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            v.add(new Violation(F_SCHEDULED_DATE, MessageId.SCHEDULED_DATE_TOO_LATE, MAX_DAYS_AHEAD));
        } else if (!calendar.isBusinessDay(date)) {
            LocalDate next = calendar.nextBusinessDay(date);
            v.add(new Violation(F_SCHEDULED_DATE, MessageId.SCHEDULED_DATE_NOT_BUSINESS_DAY, date.format(DATE),
                    next == null ? "-" : next.format(DATE)));
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
