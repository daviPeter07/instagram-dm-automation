package com.syncforge.automation.engagement.config;

import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param privateRepliesPerHour DMs por hora e por conta. A Meta aceita cerca de 750; acima do limite o envio
 *     espera, sem gastar tentativa
 * @param disconnectedRetry de quanto em quanto tempo uma DM parada por conta desconectada olha de novo
 */
@Validated
@ConfigurationProperties(prefix = "app.engagement")
public record EngagementProperties(
        @DefaultValue("700") @Min(1) int privateRepliesPerHour, @DefaultValue("15m") Duration disconnectedRetry) {}
