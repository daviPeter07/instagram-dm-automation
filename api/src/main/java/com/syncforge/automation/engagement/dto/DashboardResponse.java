package com.syncforge.automation.engagement.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Números da Visão geral. Os dias são do fuso pedido, e {@code daily} traz todos os dias do período, com
 * zero quando nada aconteceu.
 */
public record DashboardResponse(
        LocalDate from,
        LocalDate to,
        Totals totals,
        Totals previous,
        List<Day> daily,
        List<AutomationActivity> byAutomation) {

    public record Totals(long dmsSent, long peopleReached, long failures, long matchedComments) {}

    public record Day(LocalDate date, long dmsSent, long failures) {}

    public record AutomationActivity(UUID automationId, long matchedComments, long dmsSent, long failures) {}
}
