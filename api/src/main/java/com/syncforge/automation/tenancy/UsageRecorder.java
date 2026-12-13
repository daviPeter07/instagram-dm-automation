package com.syncforge.automation.tenancy;

import java.time.Instant;

/** Conta o uso de cada tenant por mês, em UTC. */
public interface UsageRecorder {

    void countPrivateReply(TenantId tenantId, Instant sentAt);
}
