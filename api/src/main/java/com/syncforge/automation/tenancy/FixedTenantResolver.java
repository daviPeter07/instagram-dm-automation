package com.syncforge.automation.tenancy;

import org.springframework.stereotype.Component;

/** Resolve sempre o tenant configurado em {@code app.tenant.fixed-slug}. Falha ao subir se ele não existir. */
@Component
class FixedTenantResolver implements TenantResolver {

    private final TenantId tenantId;

    FixedTenantResolver(TenantRepository tenants, TenancyProperties properties) {
        this.tenantId = tenants.findBySlug(properties.fixedSlug())
                .map(Tenant::tenantId)
                .orElseThrow(() -> new IllegalStateException(
                        "Tenant '%s' não encontrado. A migração de seed rodou?".formatted(properties.fixedSlug())));
    }

    @Override
    public TenantId current() {
        return tenantId;
    }
}
