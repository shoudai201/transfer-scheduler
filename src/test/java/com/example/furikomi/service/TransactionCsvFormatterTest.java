package com.example.furikomi.service;

import com.example.furikomi.domain.TransactionDirection;
import com.example.furikomi.domain.TransactionHistory;
import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** SPEC 7章 取引明細 CSV（Shift_JIS・CRLF・エスケープ）。 */
class TransactionCsvFormatterTest {

    private static TransactionHistory row(String at, TransactionDirection d, long amount, long balance, String desc) {
        return new TransactionHistory(null, OffsetDateTime.parse(at), d, amount, balance, desc, null);
    }

    @Test
    void ヘッダーと行をCRLFで出す() {
        String csv = TransactionCsvFormatter.format(List.of(
                row("2026-12-10T22:00:05+09:00", TransactionDirection.WITHDRAWAL, 50000, 1234567, "フリコミ ヤマダ タロウ")));
        assertThat(csv).isEqualTo("取引日時,区分,金額,取引後残高,摘要\r\n"
                + "2026/12/10 22:00:05,出金,50000,1234567,フリコミ ヤマダ タロウ\r\n");
    }

    @Test
    void UTCで読んだ日時もAsia_Tokyoで出す() {
        String csv = TransactionCsvFormatter.format(List.of(
                row("2026-12-10T13:00:05Z", TransactionDirection.DEPOSIT, 1, 1, "x")));
        assertThat(csv).contains("2026/12/10 22:00:05,入金,");
    }

    @Test
    void カンマ_ダブルクォート_改行を含む値は囲む() {
        assertThat(TransactionCsvFormatter.escape("a,b")).isEqualTo("\"a,b\"");
        assertThat(TransactionCsvFormatter.escape("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(TransactionCsvFormatter.escape("a\nb")).isEqualTo("\"a\nb\"");
        assertThat(TransactionCsvFormatter.escape("a\r\nb")).isEqualTo("\"a\r\nb\"");
        assertThat(TransactionCsvFormatter.escape("ふつう")).isEqualTo("ふつう");
        assertThat(TransactionCsvFormatter.escape(null)).isEmpty();
    }

    @Test
    void ShiftJISでエンコードする() {
        byte[] bytes = TransactionCsvFormatter.encode("取引日時,出金\r\n");
        assertThat(new String(bytes, Charset.forName("Windows-31J"))).isEqualTo("取引日時,出金\r\n");
        // 「取」は Shift_JIS で 2 バイト（0x8E 0xE6）
        assertThat(bytes[0]).isEqualTo((byte) 0x8E);
        assertThat(bytes[1]).isEqualTo((byte) 0xE6);
        assertThat(bytes).endsWith((byte) '\r', (byte) '\n');
    }

    @Test
    void ShiftJISで表せない文字は置き換える() {
        byte[] bytes = TransactionCsvFormatter.encode("a😀b");
        assertThat(new String(bytes, Charset.forName("Windows-31J"))).isEqualTo("a?b");
    }
}
