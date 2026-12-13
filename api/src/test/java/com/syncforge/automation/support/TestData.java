package com.syncforge.automation.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/** Dados montados direto no banco, para testes que não passam pelo cadastro. */
public final class TestData {

    public static final String IG_USER = "17841400000000000";
    public static final String USERNAME = "syncforge.company";

    private TestData() {}

    /** Apaga tudo o que a fase 2B grava, na ordem das chaves estrangeiras. */
    public static void clean(JdbcTemplate jdbc) {
        jdbc.update("delete from message_logs");
        jdbc.update("delete from public_replies");
        jdbc.update("delete from private_replies");
        jdbc.update("delete from leads");
        jdbc.update("delete from comment_events");
        jdbc.update("delete from automation_keywords");
        jdbc.update("delete from automations");
        jdbc.update("delete from instagram_media");
        jdbc.update("delete from instagram_accounts");
        jdbc.update("delete from jobs");
        jdbc.update("delete from webhook_payloads");
        jdbc.update("delete from usage_records");
        jdbc.update("delete from oauth_states");
        jdbc.update("delete from tenants where id <> ?", TestTenants.SYNCFORGE.value());
    }

    public static UUID account(JdbcTemplate jdbc, UUID tenant, String igUserId, byte[] encryptedToken) {
        return jdbc.queryForObject("""
                insert into instagram_accounts
                  (tenant_id, ig_user_id, username, access_token_encrypted, token_issued_at, token_expires_at, status)
                values (?, ?, ?, ?, now(), now() + interval '60 days', 'ACTIVE')
                returning id
                """, UUID.class, tenant, igUserId, USERNAME, encryptedToken);
    }

    /**
     * Automação ativa, com a DM "Oi {username}! Segue o link" e o link do produto.
     *
     * @param mediaIds vazio para valer em todos os posts
     */
    public static UUID automation(
            JdbcTemplate jdbc, UUID tenant, UUID account, String name, String matchType, String keyword,
            String... mediaIds) {
        UUID id = jdbc.queryForObject("""
                insert into automations (tenant_id, instagram_account_id, name, status, match_type, target,
                                         target_media_ids, public_reply_texts, dm_text, product_url)
                values (?, ?, ?, 'ACTIVE', ?, ?, ?, '{}', 'Oi {username}! Segue o link', 'https://syncforge.com/operis')
                returning id
                """, UUID.class, tenant, account, name, matchType, mediaIds.length == 0 ? "ALL_MEDIA" : "SPECIFIC_MEDIA",
                mediaIds);
        jdbc.update("insert into automation_keywords (tenant_id, automation_id, keyword_normalized) values (?, ?, ?)",
                tenant, id, keyword);
        return id;
    }
}
