package com.syncforge.automation.engagement.service;

import com.syncforge.automation.automation.AutomationMatcher;
import com.syncforge.automation.engagement.config.EngagementProperties;
import com.syncforge.automation.engagement.dto.SendPublicReplyPayload;
import com.syncforge.automation.jobs.JobQueue;
import com.syncforge.automation.meta.InstagramMessenger;
import com.syncforge.automation.tenancy.TenantId;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Estado das respostas no comentário. Como na DM, cada método é uma transação curta e a reserva
 * ({@code SENDING}) é gravada antes de chamar a Meta: um resultado ambíguo vira {@code UNKNOWN} e nunca é
 * reenviado. A resposta não muda o lead nem o comentário: quem foi atendido é decidido pela DM.
 */
@Service
@Slf4j
@Transactional
@RequiredArgsConstructor
public class PublicReplyStore {

    /** Bem acima do lease de um job: até lá, quem pegar o job de novo resolve. */
    private static final Duration STUCK_AFTER = Duration.ofMinutes(30);

    private final JdbcClient jdbc;
    private final AutomationMatcher matcher;
    private final InstagramMessenger messenger;
    private final JobQueue queue;
    private final EngagementProperties properties;
    private final Clock clock;

    public record Reply(UUID id, UUID commentEventId, UUID accountId, String commentId, String text, String status) {}

    /** Resultado da reserva de uma resposta para envio. */
    public sealed interface Claim {
        /** Marcada como enviando: pode chamar a Meta. */
        record Ready(Reply reply) implements Claim {}

        /** Nada a enviar: já terminou ou acabou de terminar aqui. */
        record Finished() implements Claim {}

        /** Ainda não: a conta está desconectada. */
        record Wait(Instant until) implements Claim {}
    }

    /**
     * Chamado na transação que marca a DM como enviada: se a automação tem resposta no comentário, sorteia o texto
     * e enfileira o envio. Um comentário tem no máximo uma resposta.
     */
    public void queueAfterDirectMessage(
            TenantId tenantId, UUID commentEventId, UUID accountId, UUID automationId, String authorUsername) {
        Optional<String> text = matcher.composePublicReply(tenantId, automationId, authorUsername);
        if (text.isEmpty()) {
            return;
        }
        Optional<UUID> created = jdbc.sql("""
                        insert into public_replies (tenant_id, comment_event_id, instagram_account_id, text, status)
                        values (:tenant, :event, :account, :text, 'PENDING')
                        on conflict (comment_event_id) do nothing
                        returning id
                        """)
                .param("tenant", tenantId.value())
                .param("event", commentEventId)
                .param("account", accountId)
                .param("text", text.get())
                .query(UUID.class)
                .optional();
        created.ifPresent(id ->
                queue.enqueue(tenantId, SendPublicReplyPayload.JOB_TYPE, new SendPublicReplyPayload(id)));
    }

    /** Reserva a resposta e marca {@code SENDING}. Ao voltar, a reserva já está gravada. */
    public Claim claim(TenantId tenantId, UUID replyId) {
        Optional<Reply> found = lock(tenantId, replyId);
        if (found.isEmpty()) {
            return new Claim.Finished();
        }
        Reply reply = found.get();
        switch (reply.status()) {
            case "PENDING" -> {}
            case "SENDING" -> {
                finish(tenantId, reply, "UNKNOWN", "O envio anterior parou no meio: não dá para saber se a resposta saiu");
                return new Claim.Finished();
            }
            default -> {
                return new Claim.Finished();
            }
        }
        Instant now = clock.instant();
        if (!messenger.canSend(tenantId, reply.accountId())) {
            return new Claim.Wait(now.plus(properties.disconnectedRetry()));
        }
        jdbc.sql("""
                        update public_replies
                        set status = 'SENDING', started_at = :now, attempts = attempts + 1, updated_at = now()
                        where id = :id and tenant_id = :tenant
                        """)
                .param("now", Timestamp.from(now))
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        return new Claim.Ready(reply);
    }

    private Optional<Reply> lock(TenantId tenantId, UUID replyId) {
        return jdbc.sql("""
                        select r.id, r.comment_event_id, r.instagram_account_id as account_id, c.comment_id, r.text,
                               r.status
                        from public_replies r
                        join comment_events c on c.id = r.comment_event_id and c.tenant_id = r.tenant_id
                        where r.id = :id and r.tenant_id = :tenant
                        for update of r
                        """)
                .param("id", replyId)
                .param("tenant", tenantId.value())
                .query(Reply.class)
                .optional();
    }

    /** A Meta aceitou. Vale mesmo que outro worker já tenha marcado como desconhecida. */
    public void sent(TenantId tenantId, Reply reply, String replyCommentId) {
        int updated = jdbc.sql("""
                        update public_replies
                        set status = 'SENT', sent_at = :now, reply_comment_id = :replyId, last_error = null,
                            updated_at = now()
                        where id = :id and tenant_id = :tenant and status in ('SENDING', 'UNKNOWN')
                        """)
                .param("now", Timestamp.from(clock.instant()))
                .param("replyId", replyCommentId)
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        if (updated > 0) {
            log(tenantId, reply, true, null);
        }
    }

    /** Não saiu e pode sair depois. */
    public void backToPending(TenantId tenantId, Reply reply, String reason) {
        jdbc.sql("""
                        update public_replies set status = 'PENDING', last_error = :reason, updated_at = now()
                        where id = :id and tenant_id = :tenant and status = 'SENDING'
                        """)
                .param("reason", reason)
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        log(tenantId, reply, false, reason);
    }

    /** Fim sem sucesso: {@code FAILED} (não saiu) ou {@code UNKNOWN} (não dá para saber). Nunca reenviada. */
    public void failed(TenantId tenantId, Reply reply, String status, String reason) {
        if (finish(tenantId, reply, status, reason)) {
            log(tenantId, reply, false, reason);
        }
    }

    /** Respostas que ficaram em {@code SENDING} porque o job morreu depois da reserva. */
    public int releaseStuckSends() {
        record Stuck(UUID tenantId, UUID id) {}
        var stuck = jdbc.sql("""
                        select tenant_id, id from public_replies
                        where status = 'SENDING' and started_at < :before
                        """)
                .param("before", Timestamp.from(clock.instant().minus(STUCK_AFTER)))
                .query(Stuck.class)
                .list();
        int released = 0;
        for (Stuck row : stuck) {
            TenantId tenantId = TenantId.of(row.tenantId());
            Optional<Reply> reply = lock(tenantId, row.id());
            if (reply.isPresent() && "SENDING".equals(reply.get().status())) {
                finish(tenantId, reply.get(), "UNKNOWN", "O envio parou no meio: não dá para saber se a resposta saiu");
                released++;
            }
        }
        return released;
    }

    /** @return falso se a resposta já tinha terminado: nada é alterado */
    private boolean finish(TenantId tenantId, Reply reply, String status, String reason) {
        int updated = jdbc.sql("""
                        update public_replies set status = :status, last_error = :reason, updated_at = now()
                        where id = :id and tenant_id = :tenant and status in ('PENDING', 'SENDING')
                        """)
                .param("status", status)
                .param("reason", reason)
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        if (updated > 0) {
            log.warn("Resposta no comentário {} terminou como {}: {}", reply.commentId(), status, reason);
        }
        return updated > 0;
    }

    /** Sem o texto e sem o token: só o necessário para investigar. */
    private void log(TenantId tenantId, Reply reply, boolean succeeded, String error) {
        jdbc.sql("""
                        insert into message_logs (tenant_id, comment_event_id, kind, request_summary, succeeded, error)
                        values (:tenant, :event, 'PUBLIC_REPLY',
                                jsonb_build_object('comment_id', cast(:commentId as text),
                                                   'message_bytes', :bytes),
                                :succeeded, :error)
                        """)
                .param("tenant", tenantId.value())
                .param("event", reply.commentEventId())
                .param("commentId", reply.commentId())
                .param("bytes", PrivateReplyStore.bytesOf(reply.text()))
                .param("succeeded", succeeded)
                .param("error", error)
                .update();
    }
}
