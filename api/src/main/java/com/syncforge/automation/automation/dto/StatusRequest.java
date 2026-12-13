package com.syncforge.automation.automation.dto;

import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull(message = "Informe se a automação fica ativa") Boolean active) {}
