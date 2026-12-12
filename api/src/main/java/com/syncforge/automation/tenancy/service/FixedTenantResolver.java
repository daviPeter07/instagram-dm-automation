package com.syncforge.automation.tenancy.service;

import com.syncforge.automation.tenancy.TenantId;
import com.syncforge.automation.tenancy.TenantResolver;
import com.syncforge.automation.tenancy.config.TenancyProperties;
import com.syncforge.automation.tenancy.entity.Tenant;
import com.syncforge.automation.tenancy.repository.TenantRepository;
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
