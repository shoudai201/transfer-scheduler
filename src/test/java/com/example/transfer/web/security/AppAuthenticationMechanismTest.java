package com.example.transfer.web.security;

import jakarta.security.enterprise.credential.UsernamePasswordCredential;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class AppAuthenticationMechanismTest {

    private static String basic(String raw) {
        return "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void Basicヘッダーを解析する() {
        UsernamePasswordCredential c = AppAuthenticationMechanism.parseBasic(basic("api-client:p:a:ss"));
        assertThat(c.getCaller()).isEqualTo("api-client");
        assertThat(c.getPasswordAsString()).isEqualTo("p:a:ss");
    }

    @Test
    void 不正なヘッダーはnull() {
        assertThat(AppAuthenticationMechanism.parseBasic(null)).isNull();
        assertThat(AppAuthenticationMechanism.parseBasic("Bearer xyz")).isNull();
        assertThat(AppAuthenticationMechanism.parseBasic("Basic !!!")).isNull();
        assertThat(AppAuthenticationMechanism.parseBasic(basic("nocolon"))).isNull();
        assertThat(AppAuthenticationMechanism.parseBasic(basic(":pw"))).isNull();
    }
}
