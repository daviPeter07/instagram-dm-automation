package com.syncforge.automation.meta.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param tokenEncryptionKey 32 bytes em Base64 */
@ConfigurationProperties(prefix = "app.meta")
public record TokenCipherProperties(String tokenEncryptionKey) {

    @Override
    public String toString() {
        return "TokenCipherProperties[tokenEncryptionKey=***]";
    }
}
