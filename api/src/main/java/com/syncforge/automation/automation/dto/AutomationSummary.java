package com.syncforge.automation.automation.dto;

import java.util.Collection;
import java.util.UUID;

public record AutomationSummary(UUID id, String name, boolean active, Collection<String> keywords) {}
