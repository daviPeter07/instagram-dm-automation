package com.syncforge.automation.automation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Partes da DM como o Davi as configurou. Só o texto é obrigatório. */
@Embeddable
public record DirectMessage(
        @Column(name = "dm_text", nullable = false) String text,
        @Column(name = "product_url") String productUrl,
        @Column(name = "utm_source") String utmSource,
        @Column(name = "utm_medium") String utmMedium,
        @Column(name = "utm_campaign") String utmCampaign,
        @Column(name = "whatsapp_number") String whatsappNumber,
        @Column(name = "whatsapp_message") String whatsappMessage) {}
