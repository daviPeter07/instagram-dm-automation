package com.syncforge.automation.meta.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.syncforge.automation.meta.config.TokenCipherProperties;
import java.util.Arrays;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class TokenCipherTests {

    private final TokenCipher cipher = cipherWithKeyOf((byte) 1);

    @Test
    void roundTrip() {
        assertThat(cipher.decrypt(cipher.encrypt("IGAA-token"))).isEqualTo("IGAA-token");
    }

    @Test
    void sameTokenEncryptsDifferently() {
        assertThat(cipher.encrypt("IGAA-token")).isNotEqualTo(cipher.encrypt("IGAA-token"));
    }

    @Test
    void tamperedBytesAreRejected() {
        byte[] stored = cipher.encrypt("IGAA-token");
        stored[stored.length - 1] ^= 1;

        assertThatIllegalStateException().isThrownBy(() -> cipher.decrypt(stored));
    }

    @Test
    void wrongKeyIsRejected() {
        byte[] stored = cipher.encrypt("IGAA-token");

        assertThatIllegalStateException()
                .isThrownBy(() -> cipherWithKeyOf((byte) 2).decrypt(stored))
                .withMessageContaining("TOKEN_ENCRYPTION_KEY");
    }

    @Test
    void unknownVersionIsRejected() {
        byte[] stored = cipher.encrypt("IGAA-token");
        stored[0] = 2;

        assertThatIllegalStateException().isThrownBy(() -> cipher.decrypt(stored)).withMessageContaining("versão");
    }

    @Test
    void truncatedBytesAreRejected() {
        assertThatIllegalStateException().isThrownBy(() -> cipher.decrypt(new byte[0]));
        assertThatIllegalStateException().isThrownBy(() -> cipher.decrypt(new byte[] {1, 2, 3}));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "chave-inválida!", "MDEyMzQ1Njc4OWFiY2RlZg=="})
    void keyMustBe32Bytes(String key) {
        var thrown = assertThatIllegalStateException()
                .isThrownBy(() -> new TokenCipher(new TokenCipherProperties(key)))
                .withMessageContaining("TOKEN_ENCRYPTION_KEY")
                .withNoCause();
        if (key != null && !key.isBlank()) {
            thrown.withMessageNotContaining(key);
        }
    }

    @Test
    void propertiesToStringHidesKey() {
        assertThat(new TokenCipherProperties("segredo").toString()).doesNotContain("segredo");
    }

    private static TokenCipher cipherWithKeyOf(byte value) {
        byte[] key = new byte[32];
        Arrays.fill(key, value);
        return new TokenCipher(new TokenCipherProperties(Base64.getEncoder().encodeToString(key)));
    }
}
