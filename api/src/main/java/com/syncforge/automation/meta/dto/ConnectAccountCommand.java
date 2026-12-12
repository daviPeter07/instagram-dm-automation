package com.syncforge.automation.meta.dto;

import com.syncforge.automation.tenancy.TenantId;
import java.time.Instant;

public record ConnectAccountCommand(
        TenantId tenantId, String igUserId, String username, String accessToken, Instant tokenIssuedAt) {

    @Override
    public String toString() {
        return "ConnectAccountCommand[tenantId=%s, igUserId=%s, username=%s, accessToken=***, tokenIssuedAt=%s]"
                .formatted(tenantId, igUserId, username, tokenIssuedAt);
    }
}
