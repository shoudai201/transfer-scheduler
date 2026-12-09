package com.example.furikomi.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MaskingTest {

    @Test
    void 口座番号は下4桁以外をマスク() {
        assertThat(Masking.accountNumber("1234567")).isEqualTo("***4567");
        assertThat(Masking.accountNumber("123")).isEqualTo("***");
        assertThat(Masking.accountNumber(null)).isNull();
    }

    @Test
    void 名義は先頭1文字以外をマスク() {
        assertThat(Masking.name("ヤマダ　タロウ")).isEqualTo("ヤ******");
        assertThat(Masking.name("")).isEmpty();
    }
}
