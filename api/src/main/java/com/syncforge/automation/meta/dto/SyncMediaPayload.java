package com.syncforge.automation.meta.dto;

import java.util.UUID;

/** Conteúdo do job {@code SYNC_MEDIA}. */
public record SyncMediaPayload(UUID accountId) {

    public static final String JOB_TYPE = "SYNC_MEDIA";
}
