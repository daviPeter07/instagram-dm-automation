package com.syncforge.automation.meta.dto;

import java.util.UUID;

/** Conteúdo do job {@code SUBSCRIBE_WEBHOOK}. */
public record SubscribeWebhookPayload(UUID accountId) {

    public static final String JOB_TYPE = "SUBSCRIBE_WEBHOOK";
}
