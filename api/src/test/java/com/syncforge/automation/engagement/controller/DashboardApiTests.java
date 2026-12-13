package com.syncforge.automation.engagement.controller;

import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syncforge.automation.support.IntegrationTest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
class DashboardApiTests {

    static final UUID OTHER_TENANT = UUID.fromString("00000000-0000-0000-0000-000000000002");
    static final ZoneId MANAUS = ZoneId.of("America/Manaus");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    final AtomicInteger sequence = new AtomicInteger();
    UUID account;
    UUID operis;
    UUID sigem;

    @BeforeEach
    void accountWithTwoAutomations() {
        clean();
        account = insertAccount(SYNCFORGE.value(), "ig-1");
        operis = insertAutomation(SYNCFORGE.value(), account, "Operis");
        sigem = insertAutomation(SYNCFORGE.value(), account, "SIGEM");
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from private_replies");
        jdbc.update("delete from leads");
        jdbc.update("delete from comment_events");
        jdbc.update("delete from automations");
        jdbc.update("delete from instagram_accounts");
        jdbc.update("delete from tenants where id = ?", OTHER_TENANT);
    }

    @Test
    void emptyAccountReturnsZerosForEveryDay() throws Exception {
        LocalDate today = LocalDate.now(MANAUS);

        mvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(today.minusDays(29).toString()))
                .andExpect(jsonPath("$.to").value(today.toString()))
                .andExpect(jsonPath("$.totals.dmsSent").value(0))
                .andExpect(jsonPath("$.totals.peopleReached").value(0))
                .andExpect(jsonPath("$.totals.failures").value(0))
                .andExpect(jsonPath("$.totals.matchedComments").value(0))
                .andExpect(jsonPath("$.daily", hasSize(30)))
                .andExpect(jsonPath("$.daily[0].date").value(today.minusDays(29).toString()))
                .andExpect(jsonPath("$.daily[29].date").value(today.toString()))
                .andExpect(jsonPath("$.daily[*].dmsSent", everyItem(is(0))))
                .andExpect(jsonPath("$.byAutomation", hasSize(0)));
    }

    @Test
    void countsOnlySentRepliesInsideThePeriod() throws Exception {
        Instant now = Instant.now();
        reply(operis, "ana", "SENT", now);
        reply(operis, "bia", "SENT", now.minus(Duration.ofDays(40)));
        reply(operis, "caio", "PENDING", now);

        mvc.perform(get("/api/dashboard").param("days", "30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.dmsSent").value(1))
                .andExpect(jsonPath("$.previous.dmsSent").value(1));
    }

    @Test
    void previousPeriodHasTheSameLengthAsTheCurrentOne() throws Exception {
        Instant now = Instant.now();
        Instant start = LocalDate.now(MANAUS).minusDays(6).atStartOfDay(MANAUS).toInstant();
        Duration elapsed = Duration.between(start, now);
        reply(operis, "ana", "SENT", start.minus(elapsed).plus(Duration.ofMinutes(5)));
        reply(operis, "bia", "SENT", start.minus(elapsed).minus(Duration.ofMinutes(5)));

        mvc.perform(get("/api/dashboard").param("days", "7").param("zone", "America/Manaus"))
                .andExpect(jsonPath("$.previous.dmsSent").value(1));
    }

    @Test
    void peopleReachedOnlyReadsCommentsOfTheSameTenant() throws Exception {
        jdbc.update("insert into tenants (id, slug, name) values (?, 'outro', 'Outro')", OTHER_TENANT);
        UUID otherAccount = insertAccount(OTHER_TENANT, "ig-2");
        UUID foreignComment = comment(OTHER_TENANT, otherAccount, null, "ana", Instant.now());
        UUID ownComment = comment(SYNCFORGE.value(), account, operis, "bia", Instant.now());
        UUID lead = jdbc.queryForObject("""
                insert into leads (tenant_id, instagram_account_id, automation_id, author_ig_id,
                                   origin_comment_event_id, origin_media_id, status)
                values (?, ?, ?, 'bia', ?, 'post-1', 'CONTACTED') returning id
                """, UUID.class, SYNCFORGE.value(), account, operis, ownComment);
        jdbc.update("""
                insert into private_replies (tenant_id, lead_id, comment_event_id, instagram_account_id, status, sent_at)
                values (?, ?, ?, ?, 'SENT', now())
                """, SYNCFORGE.value(), lead, foreignComment, account);

        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.totals.dmsSent").value(1))
                .andExpect(jsonPath("$.totals.peopleReached").value(0));
    }

    @Test
    void peopleReachedCountsEachAuthorOnce() throws Exception {
        Instant now = Instant.now();
        reply(operis, "ana", "SENT", now);
        reply(sigem, "ana", "SENT", now);

        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.totals.dmsSent").value(2))
                .andExpect(jsonPath("$.totals.peopleReached").value(1));
    }

    @Test
    void failuresIncludeUnknown() throws Exception {
        Instant now = Instant.now();
        reply(operis, "ana", "FAILED", now);
        reply(operis, "bia", "UNKNOWN", now);

        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.totals.failures").value(2))
                .andExpect(jsonPath("$.totals.dmsSent").value(0))
                .andExpect(jsonPath("$.daily[29].failures").value(2));
    }

    @Test
    void groupsByLocalDay() throws Exception {
        // 22h30 de ontem em Manaus já é hoje em UTC.
        Instant lateYesterday = LocalDate.now(MANAUS).atStartOfDay(MANAUS).toInstant().minus(Duration.ofMinutes(90));
        reply(operis, "ana", "SENT", lateYesterday);

        mvc.perform(get("/api/dashboard").param("days", "7").param("zone", "America/Manaus"))
                .andExpect(jsonPath("$.daily", hasSize(7)))
                .andExpect(jsonPath("$.daily[5].dmsSent").value(1))
                .andExpect(jsonPath("$.daily[6].dmsSent").value(0));
    }

    @Test
    void breaksDownByAutomation() throws Exception {
        Instant now = Instant.now();
        reply(operis, "ana", "SENT", now);
        reply(sigem, "ana", "SENT", now);
        reply(sigem, "bia", "SENT", now);
        comment(sigem, "bia", now); // segundo comentário da mesma pessoa: casa, mas não gera DM
        comment(null, "caio", now); // sem a palavra

        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.totals.matchedComments").value(4))
                .andExpect(jsonPath("$.byAutomation", hasSize(2)))
                .andExpect(jsonPath("$.byAutomation[0].automationId").value(sigem.toString()))
                .andExpect(jsonPath("$.byAutomation[0].dmsSent").value(2))
                .andExpect(jsonPath("$.byAutomation[0].matchedComments").value(3))
                .andExpect(jsonPath("$.byAutomation[1].automationId").value(operis.toString()))
                .andExpect(jsonPath("$.byAutomation[1].dmsSent").value(1));
    }

    @Test
    void rejectsUnsupportedPeriod() throws Exception {
        mvc.perform(get("/api/dashboard").param("days", "15"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("days"))
                .andExpect(jsonPath("$.errors[0].message").value("Escolha 7, 30 ou 90 dias"));
    }

    @Test
    void rejectsInvalidZone() throws Exception {
        mvc.perform(get("/api/dashboard").param("zone", "Lua/Base"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("zone"))
                .andExpect(jsonPath("$.errors[0].message").value("Fuso horário inválido"));
    }

    @Test
    void ignoresOtherTenants() throws Exception {
        jdbc.update("insert into tenants (id, slug, name) values (?, 'outro', 'Outro')", OTHER_TENANT);
        UUID otherAccount = insertAccount(OTHER_TENANT, "ig-2");
        UUID otherAutomation = insertAutomation(OTHER_TENANT, otherAccount, "Outro");
        Instant now = Instant.now();
        reply(OTHER_TENANT, otherAccount, otherAutomation, "ana", "SENT", now);
        reply(OTHER_TENANT, otherAccount, otherAutomation, "bia", "FAILED", now);

        mvc.perform(get("/api/dashboard"))
                .andExpect(jsonPath("$.totals.dmsSent").value(0))
                .andExpect(jsonPath("$.totals.failures").value(0))
                .andExpect(jsonPath("$.totals.matchedComments").value(0))
                .andExpect(jsonPath("$.byAutomation", hasSize(0)));
    }

    private void reply(UUID automation, String author, String status, Instant at) {
        reply(SYNCFORGE.value(), account, automation, author, status, at);
    }

    private void reply(UUID tenant, UUID igAccount, UUID automation, String author, String status, Instant at) {
        UUID event = comment(tenant, igAccount, automation, author, at);
        UUID lead = jdbc.queryForObject("""
                insert into leads (tenant_id, instagram_account_id, automation_id, author_ig_id,
                                   origin_comment_event_id, origin_media_id, status, created_at)
                values (?, ?, ?, ?, ?, 'post-1', 'CONTACTED', ?)
                returning id
                """, UUID.class, tenant, igAccount, automation, author, event, Timestamp.from(at));
        jdbc.update("""
                insert into private_replies (tenant_id, lead_id, comment_event_id, instagram_account_id, status, sent_at,
                                             created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """, tenant, lead, event, igAccount, status, "SENT".equals(status) ? Timestamp.from(at) : null,
                Timestamp.from(at), Timestamp.from(at));
    }

    private void comment(UUID automation, String author, Instant at) {
        comment(SYNCFORGE.value(), account, automation, author, at);
    }

    private UUID comment(UUID tenant, UUID igAccount, UUID automation, String author, Instant at) {
        return jdbc.queryForObject("""
                insert into comment_events (tenant_id, instagram_account_id, comment_id, media_id, author_ig_id,
                                            text, received_at, status, automation_id)
                values (?, ?, ?, 'post-1', ?, 'quero', ?, ?, ?)
                returning id
                """, UUID.class, tenant, igAccount, "c-" + sequence.incrementAndGet(), author, Timestamp.from(at),
                automation == null ? "IGNORED" : "MATCHED", automation);
    }

    private UUID insertAccount(UUID tenant, String igUserId) {
        return jdbc.queryForObject("""
                insert into instagram_accounts
                  (tenant_id, ig_user_id, username, access_token_encrypted, token_issued_at, token_expires_at, status)
                values (?, ?, 'syncforge.company', '\\x00', now(), now() + interval '60 days', 'ACTIVE')
                returning id
                """, UUID.class, tenant, igUserId);
    }

    private UUID insertAutomation(UUID tenant, UUID igAccount, String name) {
        return jdbc.queryForObject("""
                insert into automations (tenant_id, instagram_account_id, name, status, match_type, target,
                                         public_reply_texts, dm_text)
                values (?, ?, ?, 'ACTIVE', 'CONTAINS', 'ALL_MEDIA', '{}', 'Oi')
                returning id
                """, UUID.class, tenant, igAccount, name);
    }
}
