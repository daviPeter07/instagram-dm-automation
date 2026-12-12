package com.syncforge.automation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Falha se um módulo usar classe interna de outro, se houver ciclo ou dependência não declarada. */
class ModularityTests {

    private final ApplicationModules modules = ApplicationModules.of(AutomationApplication.class);

    @Test
    void modulesRespectTheirBoundaries() {
        assertThat(modules.getModuleByName("tenancy")).isPresent();
        modules.verify();
    }
}
