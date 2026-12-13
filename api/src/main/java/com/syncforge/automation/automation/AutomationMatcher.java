package com.syncforge.automation.automation;

import com.syncforge.automation.tenancy.TenantId;
import java.util.Optional;
import java.util.UUID;

/** Acha a automação que responde a um comentário e monta a DM dela. */
public interface AutomationMatcher {

    /**
     * A automação ativa da conta que pede este comentário. A do post vence a que vale para todos; entre
     * iguais, vence a mais antiga.
     */
    Optional<UUID> findFor(TenantId tenantId, UUID accountId, String mediaId, String commentText);

    /**
     * A DM como a automação está configurada agora: corrigir um link vale também para quem está na fila.
     *
     * @param username de quem comentou; pode ser nulo
     * @return vazio se a automação não existe mais
     */
    Optional<String> composeDirectMessage(TenantId tenantId, UUID automationId, String username);
}
