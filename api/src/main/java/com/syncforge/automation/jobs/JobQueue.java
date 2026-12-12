package com.syncforge.automation.jobs;

import com.syncforge.automation.tenancy.TenantId;
import java.time.Instant;
import java.util.UUID;

/**
 * Entrada da fila. Exige uma transação aberta: o job só existe se o dado que o originou também
 * for gravado.
 */
public interface JobQueue {

    UUID enqueue(TenantId tenantId, String type, Object payload);

    UUID enqueue(TenantId tenantId, String type, Object payload, Instant runAt);
}
