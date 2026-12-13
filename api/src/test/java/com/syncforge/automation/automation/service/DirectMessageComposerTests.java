package com.syncforge.automation.automation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.syncforge.automation.automation.entity.DirectMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DirectMessageComposerTests {

    private final DirectMessageComposer composer = new DirectMessageComposer();

    @Test
    void joinsTextLinkAndWhatsApp() {
        var content = new DirectMessage(
                "Oi, {username}!", "https://syncforge.com/operis", "instagram", "dm", "operis",
                "5592999999999", "Olá! Vim pelo Instagram & quero saber mais");

        assertThat(composer.compose(content, "maria")).isEqualTo("""
                Oi, maria!

                https://syncforge.com/operis?utm_source=instagram&utm_medium=dm&utm_campaign=operis

                WhatsApp: https://wa.me/5592999999999?text=Ol%C3%A1%21%20Vim%20pelo%20Instagram%20%26%20quero%20saber%20mais""");
    }

    @Test
    void optionalPartsAreLeftOut() {
        var content = new DirectMessage("Oi!", null, "instagram", null, null, null, "sem número");

        assertThat(composer.compose(content, "maria")).isEqualTo("Oi!");
    }

    @Test
    void whatsAppWithoutMessageHasNoQuery() {
        var content = new DirectMessage("Oi!", null, null, null, null, "5592999999999", null);

        assertThat(composer.compose(content, "maria")).endsWith("https://wa.me/5592999999999");
    }

    @ParameterizedTest
    @CsvSource({
        "https://a.com/p?cor=azul, https://a.com/p?cor=azul&utm_source=instagram",
        "https://a.com/p#preco, https://a.com/p?utm_source=instagram#preco",
        "https://a.com/p?, https://a.com/p?utm_source=instagram",
        "https://a.com/p?utm_source=site, https://a.com/p?utm_source=site",
        "https://a.com/p?q=a%20b, https://a.com/p?q=a%20b&utm_source=instagram"
    })
    void utmKeepsWhatTheLinkAlreadyHad(String url, String expected) {
        var content = new DirectMessage("Oi!", url, "instagram", null, null, null, null);

        assertThat(composer.compose(content, "maria")).endsWith("\n" + expected);
    }

    @Test
    void sizeIsMeasuredInBytesWithTheLongestUsername() {
        assertThat(composer.maxBytes(text("ação 🔥"))).isEqualTo(11);
        assertThat(composer.maxBytes(text("{username}"))).isEqualTo(30);
    }

    private static DirectMessage text(String text) {
        return new DirectMessage(text, null, null, null, null, null, null);
    }
}
