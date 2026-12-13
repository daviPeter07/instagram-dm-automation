package com.syncforge.automation.automation.service;

import com.syncforge.automation.automation.entity.MatchType;
import java.util.Collection;

/**
 * Diz se um comentário pede a automação. Palavra e comentário são comparados sem acento, sem maiúsculas
 * e com os espaços normalizados.
 *
 * <ul>
 *   <li>"Contém" exige a palavra inteira: {@code OPERIS!} casa, {@code operistas} não.
 *   <li>"Só a palavra" ignora pontuação e emoji em volta do comentário, a menos que a própria palavra
 *       comece ou termine com eles.
 * </ul>
 */
public final class KeywordMatcher {

    private KeywordMatcher() {}

    /** @param keywords já normalizadas, como estão gravadas */
    public static boolean matches(MatchType type, Collection<String> keywords, String comment) {
        String normalized = KeywordNormalizer.normalize(comment);
        return keywords.stream().anyMatch(keyword -> type == MatchType.EXACT
                ? matchesExactly(keyword, normalized)
                : containsWord(keyword, normalized));
    }

    private static boolean matchesExactly(String keyword, String comment) {
        if (comment.equals(keyword)) {
            return true;
        }
        boolean ownSymbols = !isWordChar(keyword.codePointAt(0)) || !isWordChar(keyword.codePointBefore(keyword.length()));
        return !ownSymbols && trimSymbols(comment).equals(keyword);
    }

    private static boolean containsWord(String keyword, String comment) {
        for (int at = comment.indexOf(keyword); at >= 0; at = comment.indexOf(keyword, at + 1)) {
            int end = at + keyword.length();
            boolean startsWord = at == 0
                    || !isWordChar(keyword.codePointAt(0))
                    || !isWordChar(comment.codePointBefore(at));
            boolean endsWord = end == comment.length()
                    || !isWordChar(keyword.codePointBefore(keyword.length()))
                    || !isWordChar(comment.codePointAt(end));
            if (startsWord && endsWord) {
                return true;
            }
        }
        return false;
    }

    /** Tira das pontas tudo o que não é letra nem número: pontuação, emoji e espaços. */
    private static String trimSymbols(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && !isWordChar(text.codePointAt(start))) {
            start += Character.charCount(text.codePointAt(start));
        }
        while (end > start && !isWordChar(text.codePointBefore(end))) {
            end -= Character.charCount(text.codePointBefore(end));
        }
        return text.substring(start, end);
    }

    private static boolean isWordChar(int codePoint) {
        return Character.isLetterOrDigit(codePoint);
    }
}
