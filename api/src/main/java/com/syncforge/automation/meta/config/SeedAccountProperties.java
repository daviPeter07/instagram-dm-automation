package com.syncforge.automation.meta.config;

import java.time.Instant;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Conta do Instagram vinda do ambiente ({@code META_*}). Tudo vazio significa "ainda sem conta". */
@ConfigurationProperties(prefix = "app.meta.account")
record SeedAccountProperties(String igUserId, String username, String accessToken, Instant tokenIssuedAt) {

    @Override
    public String toString() {
        return "SeedAccountProperties[igUserId=%s, username=%s, accessToken=***, tokenIssuedAt=%s]"
                .formatted(igUserId, username, tokenIssuedAt);
    }
}
