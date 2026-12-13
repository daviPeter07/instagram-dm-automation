package com.syncforge.automation.meta;

import com.syncforge.automation.tenancy.TenantId;
import java.util.UUID;

/** Envia mensagens pela conta do Instagram. */
public interface InstagramMessenger {

    /** Falso enquanto a conta estiver desconectada, esperando um token novo. */
    boolean canSend(TenantId tenantId, UUID accountId);

    /**
     * Resposta privada a um comentário: a DM chega para quem comentou. A Meta aceita uma por comentário,
     * em até 7 dias. Nunca lança exceção: cada desfecho é um {@link SendResult}.
     */
    SendResult sendPrivateReply(TenantId tenantId, UUID accountId, String commentId, String text);

    /** Resposta pública, embaixo do comentário. Nunca lança exceção: cada desfecho é um {@link SendResult}. */
    SendResult replyToComment(TenantId tenantId, UUID accountId, String commentId, String text);
}
