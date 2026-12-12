package com.syncforge.automation.tenancy;

import java.util.Objects;
import java.util.UUID;

/** Identificador de tenant. Todo acesso a dados de cliente recebe um. */
public record TenantId(UUID value) {

    public TenantId {
        Objects.requireNonNull(value, "tenant id é obrigatório");
    }

    public static TenantId of(UUID value) {
        return new TenantId(value);
    }
}
