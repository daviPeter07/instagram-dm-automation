package com.syncforge.automation.engagement.service;

import com.syncforge.automation.automation.AutomationMatcher;
import com.syncforge.automation.engagement.config.EngagementProperties;
import com.syncforge.automation.engagement.usecase.ProcessCommentUseCase;
import com.syncforge.automation.leads.LeadRegistry;
import com.syncforge.automation.leads.LeadStatus;
import com.syncforge.automation.meta.InstagramMessenger;
import com.syncforge.automation.tenancy.TenantId;
import com.syncforge.automation.tenancy.UsageRecorder;
import java.nio.charset.StandardCharsets;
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

/** Estado das DMs. Cada método é uma transação curta: nenhuma fica aberta durante a chamada à Meta. */
@Service
@Slf4j
@Transactional
@RequiredArgsConstructor
public class PrivateReplyStore {

    private static final Duration HOUR = Duration.ofHours(1);
    /** Bem acima do lease de um job: até lá, quem pegar o job de novo resolve. */
    private static final Duration STUCK_AFTER = Duration.ofMinutes(30);

    private final JdbcClient jdbc;
    private final AutomationMatcher matcher;
    private final InstagramMessenger messenger;
    private final LeadRegistry leads;
    private final UsageRecorder usage;
    private final PublicReplyStore publicReplies;
    private final EngagementProperties properties;
    private final Clock clock;

    public record Reply(
            UUID id, UUID leadId, UUID commentEventId, UUID accountId, String commentId, String authorUsername,
            Instant commentedAt, UUID automationId, String status) {}

    /** Resultado da reserva de uma DM para envio. */
    public sealed interface Claim {
        /** Marcada como enviando: pode chamar a Meta. */
        record Ready(Reply reply, String text) implements Claim {}

        /** Nada a enviar: já terminou ou acabou de terminar aqui. */
        record Finished() implements Claim {}

        /** Ainda não: limite por hora ou conta desconectada. */
        record Wait(Instant until) implements Claim {}
    }

    /**
     * Reserva a DM: confere prazo, conta e limite por hora, e marca {@code SENDING}. Ao voltar, a reserva
     * já está gravada, então um worker que cair depois disso não reenvia.
     */
    public Claim claim(TenantId tenantId, UUID replyId) {
        Optional<Reply> found = lock(tenantId, replyId);
        if (found.isEmpty()) {
            return new Claim.Finished();
        }
        return claim(tenantId, found.get());
    }

    private Optional<Reply> lock(TenantId tenantId, UUID replyId) {
        return jdbc.sql("""
                        select p.id, p.lead_id, p.comment_event_id, p.instagram_account_id as account_id, c.comment_id,
                               c.author_username, coalesce(c.commented_at, c.received_at) as commented_at,
                               l.automation_id, p.status
                        from private_replies p
                        join comment_events c on c.id = p.comment_event_id and c.tenant_id = p.tenant_id
                        join leads l on l.id = p.lead_id and l.tenant_id = p.tenant_id
                        where p.id = :id and p.tenant_id = :tenant
                        for update of p
                        """)
                .param("id", replyId)
                .param("tenant", tenantId.value())
                .query(Reply.class)
                .optional();
    }

    private Claim claim(TenantId tenantId, Reply reply) {
        Instant now = clock.instant();
        switch (reply.status()) {
            case "PENDING" -> {}
            case "SENDING" -> {
                finish(tenantId, reply, "UNKNOWN", "O envio anterior parou no meio: não dá para saber se a DM chegou");
                return new Claim.Finished();
            }
            default -> {
                return new Claim.Finished();
            }
        }
        if (!reply.commentedAt().plus(ProcessCommentUseCase.REPLY_WINDOW).isAfter(now)) {
            finish(tenantId, reply, "FAILED", "Passou o prazo de 7 dias da Meta para responder o comentário");
            return new Claim.Finished();
        }
        if (!messenger.canSend(tenantId, reply.accountId())) {
            return new Claim.Wait(now.plus(properties.disconnectedRetry()));
        }
        Optional<String> text = matcher.composeDirectMessage(tenantId, reply.automationId(), reply.authorUsername());
        if (text.isEmpty()) {
            finish(tenantId, reply, "FAILED", "A automação não existe mais");
            return new Claim.Finished();
        }
        Optional<Instant> freeAt = hourlyLimitFreesAt(tenantId, reply.accountId(), now);
        if (freeAt.isPresent()) {
            return new Claim.Wait(freeAt.get());
        }
        jdbc.sql("""
                        update private_replies
                        set status = 'SENDING', started_at = :now, attempts = attempts + 1, updated_at = now()
                        where id = :id and tenant_id = :tenant
                        """)
                .param("now", Timestamp.from(now))
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        return new Claim.Ready(reply, text.get());
    }

    /** Quando abre vaga, se as DMs começadas na última hora já chegaram ao limite. */
    private Optional<Instant> hourlyLimitFreesAt(TenantId tenantId, UUID accountId, Instant now) {
        record Window(int started, Instant oldest) {}
        Window window = jdbc.sql("""
                        select count(*) as started, min(started_at) as oldest
                        from private_replies
                        where tenant_id = :tenant and instagram_account_id = :account and started_at > :since
                        """)
                .param("tenant", tenantId.value())
                .param("account", accountId)
                .param("since", Timestamp.from(now.minus(HOUR)))
                .query(Window.class)
                .single();
        if (window.started() < properties.privateRepliesPerHour()) {
            return Optional.empty();
        }
        log.info("Limite de {} DMs por hora atingido: a próxima espera vaga", properties.privateRepliesPerHour());
        return Optional.of(window.oldest().plus(HOUR));
    }

    /**
     * DMs que ficaram em {@code SENDING} porque o job morreu depois da reserva (acabaram as tentativas, lease
     * vencido na última). Não dá para saber se saíram: viram {@code UNKNOWN}.
     */
    public int releaseStuckSends() {
        record Stuck(UUID tenantId, UUID id) {}
        var stuck = jdbc.sql("""
                        select tenant_id, id from private_replies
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
                finish(tenantId, reply.get(), "UNKNOWN", "O envio parou no meio: não dá para saber se a DM chegou");
                released++;
            }
        }
        return released;
    }

    /** A Meta aceitou. Vale mesmo que outro worker já tenha marcado como desconhecido. */
    public void sent(TenantId tenantId, Reply reply, int messageBytes) {
        Instant now = clock.instant();
        int updated = jdbc.sql("""
                        update private_replies
                        set status = 'SENT', sent_at = :now, last_error = null, updated_at = now()
                        where id = :id and tenant_id = :tenant and status in ('SENDING', 'UNKNOWN')
                        """)
                .param("now", Timestamp.from(now))
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        if (updated == 0) {
            return;
        }
        leads.changeStatus(tenantId, reply.leadId(), LeadStatus.CONTACTED);
        updateComment(tenantId, reply, "REPLIED", null);
        usage.countPrivateReply(tenantId, now);
        log(tenantId, reply, messageBytes, true, null);
        publicReplies.queueAfterDirectMessage(
                tenantId, reply.commentEventId(), reply.accountId(), reply.automationId(), reply.authorUsername());
    }

    /** A DM não saiu e pode sair depois. */
    public void backToPending(TenantId tenantId, Reply reply, int messageBytes, String reason) {
        jdbc.sql("""
                        update private_replies set status = 'PENDING', last_error = :reason, updated_at = now()
                        where id = :id and tenant_id = :tenant and status = 'SENDING'
                        """)
                .param("reason", reason)
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        log(tenantId, reply, messageBytes, false, reason);
    }

    /** Fim sem sucesso: {@code FAILED} (não saiu) ou {@code UNKNOWN} (não dá para saber). Nunca reenviada. */
    public void failed(TenantId tenantId, Reply reply, int messageBytes, String status, String reason) {
        if (finish(tenantId, reply, status, reason)) {
            log(tenantId, reply, messageBytes, false, reason);
        }
    }

    /** @return falso se a DM já tinha terminado: nada é alterado */
    private boolean finish(TenantId tenantId, Reply reply, String status, String reason) {
        int updated = jdbc.sql("""
                        update private_replies set status = :status, last_error = :reason, updated_at = now()
                        where id = :id and tenant_id = :tenant and status in ('PENDING', 'SENDING')
                        """)
                .param("status", status)
                .param("reason", reason)
                .param("id", reply.id())
                .param("tenant", tenantId.value())
                .update();
        if (updated == 0) {
            return false;
        }
        leads.changeStatus(tenantId, reply.leadId(), "UNKNOWN".equals(status) ? LeadStatus.UNKNOWN : LeadStatus.FAILED);
        updateComment(tenantId, reply, "FAILED", reason);
        log.warn("DM do comentário {} terminou como {}: {}", reply.commentId(), status, reason);
        return true;
    }

    private void updateComment(TenantId tenantId, Reply reply, String status, String reason) {
        jdbc.sql("""
                        update comment_events set status = :status, reason = :reason, updated_at = now()
                        where id = :id and tenant_id = :tenant
                        """)
                .param("status", status)
                .param("reason", reason)
                .param("id", reply.commentEventId())
                .param("tenant", tenantId.value())
                .update();
    }

    /** Sem o texto da DM e sem o token: só o necessário para investigar. */
    private void log(TenantId tenantId, Reply reply, int messageBytes, boolean succeeded, String error) {
        jdbc.sql("""
                        insert into message_logs (tenant_id, comment_event_id, kind, request_summary, succeeded, error)
                        values (:tenant, :event, 'PRIVATE_REPLY',
                                jsonb_build_object('comment_id', cast(:commentId as text), 'message_bytes', :bytes),
                                :succeeded, :error)
                        """)
                .param("tenant", tenantId.value())
                .param("event", reply.commentEventId())
                .param("commentId", reply.commentId())
                .param("bytes", messageBytes)
                .param("succeeded", succeeded)
                .param("error", error)
                .update();
    }

    public static int bytesOf(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }
}
