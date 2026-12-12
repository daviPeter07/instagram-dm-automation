package com.syncforge.automation.jobs;

import com.syncforge.automation.tenancy.TenantId;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Job reivindicado por um worker. {@code attempts} já conta a tentativa atual. */
public record Job(UUID id, TenantId tenantId, String type, JsonNode payload, int attempts, int maxAttempts) {}
