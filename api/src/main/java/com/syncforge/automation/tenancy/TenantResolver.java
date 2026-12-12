package com.syncforge.automation.tenancy;

/**
 * Diz qual tenant está agindo em uma requisição do painel.
 *
 * <p>Nesta fase só existe a SyncForge e não há login, então a implementação é fixa
 * ({@link FixedTenantResolver}). Na fase de produto, este é o único ponto que passa a ler
 * o usuário autenticado.
 *
 * <p>Webhooks e jobs não usam este resolver: eles descobrem o tenant pela conta do
 * Instagram que veio no evento.
 */
public interface TenantResolver {

    TenantId current();
}
