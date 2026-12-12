package com.syncforge.automation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syncforge.automation.tenancy.TenantResolver;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AutomationApplicationTests {

    static final UUID SYNCFORGE = UUID.fromString("7a3d1f0e-5b2c-4c8e-9f41-2e6b8d0c9a11");

    @Autowired
    TenantResolver tenantResolver;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void resolvesSyncForgeAsTheFixedTenant() {
        assertThat(tenantResolver.current().value()).isEqualTo(SYNCFORGE);
    }

    @Test
    @Transactional
    void databaseRejectsSecondLeadForSamePersonInSameAutomation() {
        UUID account = jdbc.queryForObject("""
                insert into instagram_accounts
                  (tenant_id, ig_user_id, username, access_token_encrypted, token_issued_at, token_expires_at, status)
                values (?, 'ig-1', 'syncforge.company', '\\x00', now(), now() + interval '60 days', 'ACTIVE')
                returning id
                """, UUID.class, SYNCFORGE);
        UUID automation = jdbc.queryForObject("""
                insert into automations
                  (tenant_id, instagram_account_id, name, status, match_type, target, public_reply_texts, dm_text)
                values (?, ?, 'Operis', 'ACTIVE', 'CONTAINS', 'ALL_MEDIA', array['Te mandei no direct!'], 'Oi!')
                returning id
                """, UUID.class, SYNCFORGE, account);
        UUID firstComment = insertComment(account, "c-1");
        UUID secondComment = insertComment(account, "c-2");

        insertLead(account, automation, firstComment);

        assertThatThrownBy(() -> insertLead(account, automation, secondComment))
                .isInstanceOf(DuplicateKeyException.class);
    }

    private UUID insertComment(UUID account, String commentId) {
        return jdbc.queryForObject("""
                insert into comment_events
                  (tenant_id, instagram_account_id, comment_id, media_id, author_ig_id, text, status)
                values (?, ?, ?, 'media-1', 'author-1', 'OPERIS', 'RECEIVED')
                returning id
                """, UUID.class, SYNCFORGE, account, commentId);
    }

    private void insertLead(UUID account, UUID automation, UUID comment) {
        jdbc.update("""
                insert into leads
                  (tenant_id, instagram_account_id, automation_id, author_ig_id, origin_comment_event_id, origin_media_id, status)
                values (?, ?, ?, 'author-1', ?, 'media-1', 'PENDING')
                """, SYNCFORGE, account, automation, comment);
    }
}
