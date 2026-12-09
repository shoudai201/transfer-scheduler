package com.example.transfer.common;

/**
 * ログ・監査ログに出す個人情報のマスク。
 */
public final class Masking {

    private Masking() {
    }

    /** 口座番号を下 4 桁以外マスクする。例: 1234567 → ***4567 */
    public static String accountNumber(String number) {
        if (number == null) {
            return null;
        }
        String trimmed = number.trim();
        if (trimmed.length() <= 4) {
            return "*".repeat(trimmed.length());
        }
        return "*".repeat(trimmed.length() - 4) + trimmed.substring(trimmed.length() - 4);
    }

    /** 氏名・名義を先頭 1 文字以外マスクする。例: ヤマダ　タロウ → ヤ****** */
    public static String name(String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        int first = name.offsetByCodePoints(0, 1);
        int rest = name.codePointCount(first, name.length());
        return name.substring(0, first) + "*".repeat(rest);
    }
}
