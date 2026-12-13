package com.syncforge.automation.automation.service;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Forma única de comparar palavras e comentários: sem acento, sem maiúsculas e sem espaços sobrando. */
public final class KeywordNormalizer {

    private static final Pattern ACCENTS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

    private KeywordNormalizer() {}

    public static String normalize(String text) {
        String withoutAccents = ACCENTS.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("");
        return SPACES.matcher(withoutAccents).replaceAll(" ").strip().toLowerCase(Locale.ROOT);
    }
}
