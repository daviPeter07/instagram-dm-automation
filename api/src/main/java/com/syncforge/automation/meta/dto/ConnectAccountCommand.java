package com.syncforge.automation.meta.dto;

import com.syncforge.automation.tenancy.TenantId;
import com.syncforge.automation.meta.entity.InstagramAccount;
import java.time.Instant;

/** @param tokenExpiresAt nulo quando o token não vence (o do login do Instagram) */
public record ConnectAccountCommand(
        TenantId tenantId,
        String igUserId,
        String username,
        String accessToken,
        Instant tokenIssuedAt,
        Instant tokenExpiresAt) {

    /** Token gerado no painel da Meta, que vale {@link InstagramAccount#TOKEN_LIFETIME}. */
    public ConnectAccountCommand(
            TenantId tenantId, String igUserId, String username, String accessToken, Instant tokenIssuedAt) {
        this(tenantId, igUserId, username, accessToken, tokenIssuedAt,
                tokenIssuedAt == null ? null : tokenIssuedAt.plus(InstagramAccount.TOKEN_LIFETIME));
    }

    @Override
    public String toString() {
        return ("ConnectAccountCommand[tenantId=%s, igUserId=%s, username=%s, accessToken=***, tokenIssuedAt=%s, "
                + "tokenExpiresAt=%s]").formatted(tenantId, igUserId, username, tokenIssuedAt, tokenExpiresAt);
    }
}
