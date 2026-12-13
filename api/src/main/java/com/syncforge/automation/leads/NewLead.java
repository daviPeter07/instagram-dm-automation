package com.syncforge.automation.leads;

import com.syncforge.automation.tenancy.TenantId;
import java.util.UUID;

/** Quem pediu a DM de uma automação, e de qual comentário. */
public record NewLead(
        TenantId tenantId,
        UUID accountId,
        UUID automationId,
        String authorId,
        String authorUsername,
        UUID commentEventId,
        String mediaId) {}
