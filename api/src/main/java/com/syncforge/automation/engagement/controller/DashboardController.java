package com.syncforge.automation.engagement.controller;

import com.syncforge.automation.common.exception.FieldValidationException;
import com.syncforge.automation.engagement.dto.DashboardResponse;
import com.syncforge.automation.engagement.query.DashboardQuery;
import com.syncforge.automation.tenancy.TenantResolver;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
class DashboardController {

    private static final Set<Integer> PERIODS = Set.of(7, 30, 90);

    private final TenantResolver tenants;
    private final DashboardQuery dashboard;
    private final Clock clock;

    @GetMapping
    DashboardResponse show(
            @RequestParam(defaultValue = "30") int days,
            @RequestParam(defaultValue = "America/Manaus") String zone) {
        if (!PERIODS.contains(days)) {
            throw new FieldValidationException("days", "Escolha 7, 30 ou 90 dias");
        }
        // Só nomes de região (America/Manaus): deslocamentos como UTC+03:00 têm o sinal invertido no Postgres.
        if (!ZoneId.getAvailableZoneIds().contains(zone)) {
            throw new FieldValidationException("zone", "Fuso horário inválido");
        }
        return dashboard.load(tenants.current(), days, ZoneId.of(zone), clock.instant());
    }
}
