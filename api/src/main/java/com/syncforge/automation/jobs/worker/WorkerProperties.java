package com.syncforge.automation.jobs.worker;

import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param lease tempo máximo de um job antes de ser considerado abandonado
 * @param releaseInterval de quanto em quanto tempo procurar jobs abandonados
 */
@Validated
@ConfigurationProperties(prefix = "app.worker")
record WorkerProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("1s") Duration pollInterval,
        @DefaultValue("10") @Min(1) int concurrency,
        @DefaultValue("5m") Duration lease,
        @DefaultValue("30s") Duration releaseInterval) {}
