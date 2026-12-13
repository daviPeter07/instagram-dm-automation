package com.syncforge.automation.automation.dto;

/** Sem validação: a prévia acompanha o formulário enquanto ele ainda está incompleto. */
public record DmPreviewRequest(
        String dmText,
        String productUrl,
        String utmSource,
        String utmMedium,
        String utmCampaign,
        String whatsappNumber,
        String whatsappMessage) {}
