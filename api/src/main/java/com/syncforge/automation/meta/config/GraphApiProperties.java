package com.syncforge.automation.meta.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param baseUrl o login unificado, único disponível para apps novos desde 2026, usa {@code graph.facebook.com}
 * @param mediaFields campos pedidos por post. {@code caption} só consta na documentação do login via
 *     Facebook; se a Meta recusar, basta tirar daqui
 * @param maxPosts quantos posts buscar, do mais novo para o mais antigo
 */
@Validated
@ConfigurationProperties(prefix = "app.meta.graph-api")
public record GraphApiProperties(
        @DefaultValue("https://graph.facebook.com") String baseUrl,
        @DefaultValue("v27.0") String version,
        @DefaultValue("5s") Duration connectTimeout,
        @DefaultValue("15s") Duration readTimeout,
        @DefaultValue("id,caption,media_type,media_url,thumbnail_url,permalink,timestamp") String mediaFields,
        @DefaultValue("50") @Min(1) @Max(100) int pageSize,
        @DefaultValue("500") @Min(1) int maxPosts) {}
