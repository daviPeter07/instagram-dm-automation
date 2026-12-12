package com.syncforge.automation.jobs.worker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BackoffPolicyTests {

    @ParameterizedTest
    @CsvSource({"1, PT30S", "2, PT1M", "7, PT32M", "8, PT1H", "50, PT1H", "1000, PT1H"})
    void delayDoublesUpToOneHour(int attempt, Duration expected) {
        assertThat(BackoffPolicy.delay(attempt)).isEqualTo(expected);
    }
}
