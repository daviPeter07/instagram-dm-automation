package com.syncforge.automation.meta.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** @param expiresIn em segundos; ausente quando o token não vence (usuário do sistema) */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MetaToken(@JsonProperty("access_token") String accessToken, @JsonProperty("expires_in") Long expiresIn) {

    @Override
    public String toString() {
        return "MetaToken[accessToken=***, expiresIn=%s]".formatted(expiresIn);
    }
}
