package com.example.furikomi.service;

import com.example.furikomi.common.SystemClock;
import com.example.furikomi.domain.TransactionHistory;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 取引明細 CSV の生成（SPEC 7章）。Shift_JIS（Windows-31J）、CRLF、ヘッダーあり。
 */
public final class TransactionCsvFormatter {

    public static final Charset CHARSET = Charset.forName("Windows-31J");
    static final String CRLF = "\r\n";
    static final String HEADER = "取引日時,区分,金額,取引後残高,摘要";
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");

    private TransactionCsvFormatter() {
    }

    public static String format(List<TransactionHistory> rows) {
        StringBuilder sb = new StringBuilder(HEADER).append(CRLF);
        for (TransactionHistory t : rows) {
            sb.append(escape(SystemClock.toLocalZone(t.getTransactedAt()).format(DATE_TIME))).append(',')
                    .append(escape(t.getDirection().label())).append(',')
                    .append(t.getAmount()).append(',')
                    .append(t.getBalanceAfter()).append(',')
                    .append(escape(t.getDescription()))
                    .append(CRLF);
        }
        return sb.toString();
    }

    /** CSV を Windows-31J のバイト列にする。表せない文字は「?」に置き換える。 */
    public static byte[] encode(String csv) {
        CharsetEncoder encoder = CHARSET.newEncoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
                .replaceWith(new byte[]{'?'});
        try {
            ByteBuffer buf = encoder.encode(CharBuffer.wrap(csv));
            byte[] bytes = new byte[buf.remaining()];
            buf.get(bytes);
            return bytes;
        } catch (CharacterCodingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** カンマ・ダブルクォート・改行を含む値はダブルクォートで囲み、内部の " は "" にする。 */
    static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\r") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
