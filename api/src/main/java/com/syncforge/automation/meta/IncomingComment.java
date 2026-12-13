package com.syncforge.automation.meta;

import com.syncforge.automation.tenancy.TenantId;
import java.time.Instant;
import java.util.UUID;

/**
 * Comentário que a Meta avisou pelo webhook, já ligado à conta e ao tenant.
 *
 * @param authorUsername pode ser nulo
 * @param commentedAt quando a Meta enviou o aviso; nulo se ela não informou
 * @param fromOwnAccount a própria conta comentou (por exemplo, respondendo alguém)
 */
public record IncomingComment(
        TenantId tenantId,
        UUID accountId,
        String commentId,
        String mediaId,
        String authorId,
        String authorUsername,
        String text,
        Instant commentedAt,
        boolean fromOwnAccount) {}
