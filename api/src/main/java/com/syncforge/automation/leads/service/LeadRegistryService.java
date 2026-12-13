package com.syncforge.automation.leads.service;

import com.syncforge.automation.leads.LeadRegistry;
import com.syncforge.automation.leads.LeadStatus;
import com.syncforge.automation.leads.NewLead;
import com.syncforge.automation.tenancy.TenantId;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Usa {@code on conflict do nothing}: com o {@code save} do Hibernate, a repetição quebraria a transação
 * inteira de quem chamou.
 */
@Service
@Transactional
@RequiredArgsConstructor
class LeadRegistryService implements LeadRegistry {

    private final JdbcClient jdbc;

    @Override
    public Optional<UUID> registerFirstContact(NewLead lead) {
        return jdbc.sql("""
                        insert into leads (tenant_id, instagram_account_id, automation_id, author_ig_id, author_username,
                                           origin_comment_event_id, origin_media_id, status)
                        values (:tenant, :account, :automation, :authorId, :username, :event, :mediaId, 'PENDING')
                        on conflict (automation_id, author_ig_id) do nothing
                        returning id
                        """)
                .param("tenant", lead.tenantId().value())
                .param("account", lead.accountId())
                .param("automation", lead.automationId())
                .param("authorId", lead.authorId())
                .param("username", lead.authorUsername())
                .param("event", lead.commentEventId())
                .param("mediaId", lead.mediaId())
                .query(UUID.class)
                .optional();
    }

    @Override
    public void changeStatus(TenantId tenantId, UUID leadId, LeadStatus status) {
        jdbc.sql("update leads set status = :status, updated_at = now() where id = :id and tenant_id = :tenant")
                .param("status", status.name())
                .param("id", leadId)
                .param("tenant", tenantId.value())
                .update();
    }
}
