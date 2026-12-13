package com.syncforge.automation.leads;

import com.syncforge.automation.tenancy.TenantId;
import java.util.Optional;
import java.util.UUID;

/** Regra da primeira vez: cada pessoa é atendida uma só vez por automação. */
public interface LeadRegistry {

    /**
     * Registra a pessoa como lead da automação. Garantido pelo banco, mesmo com comentários ao mesmo tempo.
     *
     * @return o lead novo, ou vazio se a pessoa já era lead desta automação
     */
    Optional<UUID> registerFirstContact(NewLead lead);

    void changeStatus(TenantId tenantId, UUID leadId, LeadStatus status);
}
