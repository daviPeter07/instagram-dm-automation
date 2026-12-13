package com.syncforge.automation.meta;

import java.time.Instant;
import java.util.UUID;

/**
 * @param connected falso quando a Meta recusou o token; {@code lastError} diz por quê
 * @param lastSyncedAt última busca de posts que terminou bem; nulo se nunca houve
 */
public record ConnectedAccount(
        UUID id, String username, boolean connected, String lastError, Instant lastSyncedAt) {}
