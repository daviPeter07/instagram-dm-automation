package com.syncforge.automation.meta.usecase;

import com.syncforge.automation.meta.CommentListener;
import com.syncforge.automation.meta.IncomingComment;
import com.syncforge.automation.meta.dto.WebhookNotification;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.mapper.WebhookMapper;
import com.syncforge.automation.meta.mapper.WebhookMapper.ReceivedComment;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Grava o aviso da Meta e entrega cada comentário, tudo numa transação. Nada de regra nem de chamada à Meta aqui. */
@Service
@Slf4j
@RequiredArgsConstructor
public class ReceiveWebhookUseCase {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final InstagramAccountRepository accounts;
    private final CommentListener listener;

    /** @throws InvalidWebhookException se o corpo não for JSON */
    @Transactional
    public void execute(byte[] body) {
        WebhookNotification notification;
        try {
            notification = json.readValue(body, WebhookNotification.class);
        } catch (JacksonException e) {
            throw new InvalidWebhookException();
        }
        jdbc.sql("insert into webhook_payloads (signature_valid, payload) values (true, cast(:payload as jsonb))")
                .param("payload", new String(body, StandardCharsets.UTF_8))
                .update();
        for (ReceivedComment comment : WebhookMapper.comments(notification)) {
            Optional<InstagramAccount> account = accounts.findByIgUserId(comment.igUserId());
            if (account.isEmpty()) {
                log.warn("Comentário {} de uma conta que não está cadastrada ({})", comment.commentId(), comment.igUserId());
                continue;
            }
            listener.onComment(toIncoming(account.get(), comment));
        }
    }

    private static IncomingComment toIncoming(InstagramAccount account, ReceivedComment comment) {
        boolean own = account.getIgUserId().equals(comment.authorId())
                || account.getUsername().equalsIgnoreCase(comment.authorUsername());
        return new IncomingComment(account.getTenantId(), account.getId(), comment.commentId(), comment.mediaId(),
                comment.authorId(), comment.authorUsername(), comment.text(), comment.sentAt(), own);
    }

    /** O corpo assinado não é um JSON. */
    public static class InvalidWebhookException extends RuntimeException {
        InvalidWebhookException() {
            super("O aviso da Meta não é um JSON");
        }
    }
}
