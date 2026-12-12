package com.syncforge.automation.jobs.worker;

import java.time.Duration;

/** 30s, 1min, 2min... dobrando até o teto de 1h. */
final class BackoffPolicy {

    private static final Duration BASE = Duration.ofSeconds(30);
    private static final Duration MAX = Duration.ofHours(1);
    private static final int FIRST_ATTEMPT_AT_MAX = 8;

    private BackoffPolicy() {}

    static Duration delay(int attempt) {
        return attempt >= FIRST_ATTEMPT_AT_MAX ? MAX : BASE.multipliedBy(1L << (attempt - 1));
    }
}
