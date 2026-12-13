package com.syncforge.automation.engagement.usecase;

import com.syncforge.automation.automation.AutomationMatcher;
import com.syncforge.automation.engagement.dto.SendPrivateReplyPayload;
import com.syncforge.automation.jobs.JobQueue;
import com.syncforge.automation.leads.LeadRegistry;
import com.syncforge.automation.leads.NewLead;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decide se o comentário recebe a DM: acha a automação, aplica a regra da primeira vez e cria a DM na
 * fila. O motivo de cada descarte fica em {@code comment_events.reason}. Rodar de novo não muda nada.
 */
@Service
@RequiredArgsConstructor
public class ProcessCommentUseCase {

    /** Prazo da Meta para responder um comentário em privado. */
    public static final Duration REPLY_WINDOW = Duration.ofDays(7);

    private final JdbcClient jdbc;
    private final AutomationMatcher matcher;
    private final LeadRegistry leads;
    private final JobQueue queue;
    private final Clock clock;

    private record Event(
            UUID instagramAccountId, String mediaId, String authorIgId, String authorUsername, String text,
            Instant commentedAt) {}

    @Transactional
    public void execute(TenantId tenantId, UUID commentEventId) {
        Optional<Event> found = jdbc.sql("""
                        select instagram_account_id, media_id, author_ig_id, author_username, text,
                               coalesce(commented_at, received_at) as commented_at
                        from comment_events
                        where id = :id and tenant_id = :tenant and status = 'RECEIVED'
                        for update
                        """)
                .param("id", commentEventId)
                .param("tenant", tenantId.value())
                .query(Event.class)
                .optional();
        if (found.isEmpty()) {
            return;
        }
        Event event = found.get();
        if (event.commentedAt().plus(REPLY_WINDOW).isBefore(clock.instant())) {
            ignore(tenantId, commentEventId, null, "Comentário com mais de 7 dias: a Meta não deixa mais responder");
            return;
        }
        Optional<UUID> automation =
                matcher.findFor(tenantId, event.instagramAccountId(), event.mediaId(), event.text());
        if (automation.isEmpty()) {
            ignore(tenantId, commentEventId, null, "Nenhuma automação ativa com esta palavra neste post");
            return;
        }
        Optional<UUID> lead = leads.registerFirstContact(new NewLead(tenantId, event.instagramAccountId(),
                automation.get(), event.authorIgId(), event.authorUsername(), commentEventId, event.mediaId()));
        if (lead.isEmpty()) {
            ignore(tenantId, commentEventId, automation.get(), "Esta pessoa já recebeu a DM desta automação");
            return;
        }
        UUID reply = jdbc.sql("""
                        insert into private_replies (tenant_id, lead_id, comment_event_id, instagram_account_id, status)
                        values (:tenant, :lead, :event, :account, 'PENDING')
                        returning id
                        """)
                .param("tenant", tenantId.value())
                .param("lead", lead.get())
                .param("event", commentEventId)
                .param("account", event.instagramAccountId())
                .query(UUID.class)
                .single();
        update(tenantId, commentEventId, "MATCHED", automation.get(), null);
        queue.enqueue(tenantId, SendPrivateReplyPayload.JOB_TYPE, new SendPrivateReplyPayload(reply));
    }

    private void ignore(TenantId tenantId, UUID commentEventId, UUID automationId, String reason) {
        update(tenantId, commentEventId, "IGNORED", automationId, reason);
    }

    private void update(TenantId tenantId, UUID commentEventId, String status, UUID automationId, String reason) {
        jdbc.sql("""
                        update comment_events
                        set status = :status, automation_id = :automation, reason = :reason, updated_at = now()
                        where id = :id and tenant_id = :tenant
                        """)
                .param("status", status)
                .param("automation", automationId)
                .param("reason", reason)
                .param("id", commentEventId)
                .param("tenant", tenantId.value())
                .update();
    }
}
