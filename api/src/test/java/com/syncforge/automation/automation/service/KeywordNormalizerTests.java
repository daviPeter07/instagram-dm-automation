package com.syncforge.automation.automation.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class KeywordNormalizerTests {

    @ParameterizedTest
    @CsvSource({
        "OPERIS, operis",
        "' Operís ', operis",
        "PROMOÇÃO, promocao",
        "'quero   o  link', quero o link",
        "' quero ', quero",
        "'  ', ''",
        "🔥, 🔥"
    })
    void ignoresCaseAccentsAndExtraSpaces(String typed, String expected) {
        assertThat(KeywordNormalizer.normalize(typed)).isEqualTo(expected);
    }
}
