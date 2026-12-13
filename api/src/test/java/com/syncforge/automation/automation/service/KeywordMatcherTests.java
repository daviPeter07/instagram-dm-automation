package com.syncforge.automation.automation.service;

import static com.syncforge.automation.automation.entity.MatchType.CONTAINS;
import static com.syncforge.automation.automation.entity.MatchType.EXACT;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class KeywordMatcherTests {

    @Test
    void containsIgnoresAccentsAndCase() {
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("operis"), "Quero o ÓPERIS, por favor")).isTrue();
    }

    @Test
    void containsNeedsTheWholeWord() {
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("operis"), "OPERIS!")).isTrue();
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("operis"), "#operis")).isTrue();
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("operis"), "operistas")).isFalse();
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("operis"), "superis operis2")).isFalse();
    }

    @Test
    void containsFindsAPhraseWithAnySpacing() {
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("eu quero"), "Oi,  EU   QUERO!")).isTrue();
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("eu quero"), "eu queroo")).isFalse();
    }

    @Test
    void containsFindsAnEmoji() {
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("🔥"), "lindo🔥🔥")).isTrue();
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("🔥"), "lindo")).isFalse();
    }

    @Test
    void containsMatchesAnyOfTheKeywords() {
        assertThat(KeywordMatcher.matches(CONTAINS, Set.of("operis", "sigem"), "quero o sigem")).isTrue();
    }

    @Test
    void exactIgnoresPunctuationAndEmojiAround() {
        assertThat(KeywordMatcher.matches(EXACT, Set.of("operis"), "OPERIS!!")).isTrue();
        assertThat(KeywordMatcher.matches(EXACT, Set.of("operis"), "🔥 Óperis 🔥")).isTrue();
        assertThat(KeywordMatcher.matches(EXACT, Set.of("operis"), "quero operis")).isFalse();
    }

    @Test
    void exactKeepsTheKeywordsOwnPunctuation() {
        assertThat(KeywordMatcher.matches(EXACT, Set.of("eu quero!"), "Eu quero!")).isTrue();
        assertThat(KeywordMatcher.matches(EXACT, Set.of("eu quero!"), "eu quero")).isFalse();
        assertThat(KeywordMatcher.matches(EXACT, Set.of("🔥"), "🔥")).isTrue();
        assertThat(KeywordMatcher.matches(EXACT, Set.of("🔥"), "🔥🔥")).isFalse();
    }
}
