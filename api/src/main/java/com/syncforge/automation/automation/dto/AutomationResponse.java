package com.syncforge.automation.automation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.syncforge.automation.automation.entity.AutomationTarget;
import com.syncforge.automation.automation.entity.MatchType;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AutomationResponse(
        UUID id,
        String name,
        boolean active,
        MatchType matchType,
        AutomationTarget target,
        List<String> mediaIds,
        Collection<String> keywords,
        List<String> publicReplies,
        String dmText,
        String productUrl,
        String utmSource,
        String utmMedium,
        String utmCampaign,
        String whatsappNumber,
        String whatsappMessage) {}
