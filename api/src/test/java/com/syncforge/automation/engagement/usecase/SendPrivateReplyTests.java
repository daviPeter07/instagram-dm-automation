package com.syncforge.automation.engagement.usecase;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.syncforge.automation.engagement.service.PrivateReplyStore;
import com.syncforge.automation.engagement.worker.SendPrivateReplyJobHandler;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.dto.ConnectAccountCommand;
import com.syncforge.automation.meta.usecase.ConnectInstagramAccountUseCase;
import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.support.TestData;
import com.syncforge.automation.tenancy.TenantId;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class SendPrivateReplyTests {

    static final String TOKEN = "EAAG-token-secreto";
    static final String PATH = "/v27.0/" + TestData.IG_USER + "/messages";
    static final int HOURLY_LIMIT = 3;
    static final TenantId OTHER_TENANT = TenantId.of(UUID.fromString("00000000-0000-0000-0000-000000000002"));

    @RegisterExtension
    static WireMockExtension meta =
            WireMockExtension.newInstance().options(WireMockConfiguration.options().dynamicPort()).build();

    @DynamicPropertySource
    static void fakeMeta(DynamicPropertyRegistry registry) {
        registry.add("app.meta.graph-api.base-url", meta::baseUrl);
        registry.add("app.meta.graph-api.read-timeout", () -> "500ms");
        registry.add("app.engagement.private-replies-per-hour", () -> HOURLY_LIMIT);
    }

    @Autowired
    SendPrivateReplyJobHandler handler;

    @Autowired
    ProcessCommentUseCase processComment;

    @Autowired
    PrivateReplyStore store;

    @Autowired
    ConnectInstagramAccountUseCase connectAccount;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    final AtomicInteger sequence = new AtomicInteger();
    UUID account;

    @BeforeEach
    void accountWithAnAutomation() {
        TestData.clean(jdbc);
        connect(TOKEN, Instant.now().minus(Duration.ofDays(1)));
        account = jdbc.queryForObject("select id from instagram_accounts", UUID.class);
        TestData.automation(jdbc, SYNCFORGE.value(), account, "Operis", "CONTAINS", "operis");
    }

    @AfterEach
    void cleanUp() {
        TestData.clean(jdbc);
    }

    @Test
    void sendsTheDmAndRecordsIt() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(okJson("{\"recipient_id\": \"r-1\", \"message_id\": \"m-1\"}")));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        meta.verify(postRequestedFor(urlPathEqualTo(PATH))
                .withHeader("Authorization", equalTo("Bearer " + TOKEN))
                .withRequestBody(equalToJson("""
                        {"recipient": {"comment_id": "c-1"},
                         "message": {"text": "Oi ana! Segue o link\\n\\nhttps://syncforge.com/operis"}}""")));
        assertThat(jdbc.queryForMap("select status, attempts, sent_at is not null as dated, started_at is not null as started from private_replies"))
                .containsEntry("status", "SENT").containsEntry("attempts", 1)
                .containsEntry("dated", true).containsEntry("started", true);
        assertThat(leadStatus()).isEqualTo("CONTACTED");
        assertThat(commentStatus()).isEqualTo("REPLIED");
        assertThat(jdbc.queryForObject("select private_replies_sent from usage_records", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForMap("select kind, succeeded, request_summary::text as summary from message_logs"))
                .containsEntry("kind", "PRIVATE_REPLY").containsEntry("succeeded", true)
                .satisfies(row -> assertThat((String) row.get("summary")).contains("c-1").doesNotContain("Segue o link"));
    }

    @Test
    void sendingAgainAfterSuccessDoesNotCallMeta() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(okJson("{\"message_id\": \"m-1\"}")));
        UUID reply = pendingReply("ana-id");

        send(reply);
        send(reply);

        meta.verify(1, postRequestedFor(urlPathEqualTo(PATH)));
    }

    @Test
    void aRateLimitIsTriedAgain() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(metaError(429, 4, "Application request limit reached")));
        UUID reply = pendingReply("ana-id");

        assertThat(catchThrowable(() -> send(reply))).isNotNull();

        assertThat(replyStatus()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select last_error from private_replies", String.class)).contains("código 4");
    }

    @Test
    void aServerErrorFromMetaIsUnknownEvenWithAnExplanation() throws Exception {
        // A Meta pode ter entregue a DM e mesmo assim responder 5xx: reenviar arriscaria DM em dobro.
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(metaError(500, 2, "Service temporarily unavailable")));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertUnknown();
    }

    @Test
    void anErrorWithoutCodeIsARefusal() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(403)
                .withHeader("Content-Type", "application/json").withBody("{\"error\": {\"message\": \"Blocked\"}}")));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertThat(replyStatus()).isEqualTo("FAILED");
    }

    @Test
    void aRedirectIsUnknown() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(302).withHeader("Location", "/outro")));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertUnknown();
    }

    @Test
    void aFailureBeforeCallingMetaKeepsTheDmWaiting() throws Exception {
        UUID reply = pendingReply("ana-id");
        jdbc.update("update instagram_accounts set access_token_encrypted = '\\x0102'");

        assertThat(catchThrowable(() -> send(reply))).isNotNull();

        assertThat(replyStatus()).isEqualTo("PENDING");
        meta.verify(0, postRequestedFor(urlPathEqualTo(PATH)));
    }

    @Test
    void aDmStuckSendingAfterTheJobDiedBecomesUnknown() throws Exception {
        UUID reply = pendingReply("ana-id");
        jdbc.update("update private_replies set status = 'SENDING', started_at = ?",
                Timestamp.from(Instant.now().minus(Duration.ofHours(1))));

        store.releaseStuckSends();

        assertUnknown();
    }

    @Test
    void aLateFailureDoesNotOverwriteAnUnknownDm() throws Exception {
        pendingReply("ana-id");
        jdbc.update("update private_replies set status = 'UNKNOWN'");
        jdbc.update("update leads set status = 'UNKNOWN'");
        PrivateReplyStore.Reply reply = jdbc.queryForObject("""
                select p.id, p.lead_id, p.comment_event_id, p.instagram_account_id, c.comment_id, c.author_username,
                       c.commented_at, l.automation_id, p.status
                from private_replies p join comment_events c on c.id = p.comment_event_id join leads l on l.id = p.lead_id
                """, (rs, i) -> new PrivateReplyStore.Reply(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                rs.getObject(3, UUID.class), rs.getObject(4, UUID.class), rs.getString(5), rs.getString(6),
                rs.getTimestamp(7).toInstant(), rs.getObject(8, UUID.class), rs.getString(9)));

        store.failed(SYNCFORGE, reply, 10, "FAILED", "recusada");

        assertThat(replyStatus()).isEqualTo("UNKNOWN");
        assertThat(leadStatus()).isEqualTo("UNKNOWN");
    }

    @Test
    void aServerErrorWithoutBodyIsUnknownAndNeverResent() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(502)));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);
        send(reply);

        assertUnknown();
        meta.verify(1, postRequestedFor(urlPathEqualTo(PATH)));
    }

    @Test
    void aTimeoutIsUnknown() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(okJson("{}").withFixedDelay(1500)));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertUnknown();
        // A Meta simulada só registra a chamada depois do atraso: espera, para não cair no próximo teste.
        Instant limit = Instant.now().plusSeconds(5);
        while (meta.findAll(postRequestedFor(urlPathEqualTo(PATH))).isEmpty() && Instant.now().isBefore(limit)) {
            Thread.sleep(50);
        }
    }

    @Test
    void aConnectionCutMidwayIsUnknown() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertUnknown();
    }

    @Test
    void aRefusedTokenDisconnectsAndWaitsForANewOne() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(metaError(400, 190, "Error validating " + TOKEN)));
        UUID reply = pendingReply("ana-id");

        JobOutcome outcome = send(reply);

        assertThat(outcome).isInstanceOfSatisfying(JobOutcome.Postpone.class, postpone ->
                assertThat(postpone.runAt()).isAfter(Instant.now().plus(Duration.ofMinutes(14))));
        assertThat(replyStatus()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select status from instagram_accounts", String.class)).isEqualTo("DISCONNECTED");
        assertThat(jdbc.queryForObject("select last_error from private_replies", String.class)).doesNotContain(TOKEN);
    }

    @Test
    void aNewTokenResumesWhatWasWaiting() throws Exception {
        UUID reply = pendingReply("ana-id");
        jdbc.update("update instagram_accounts set status = 'DISCONNECTED'");
        assertThat(send(reply)).isInstanceOf(JobOutcome.Postpone.class);
        meta.verify(0, postRequestedFor(urlPathEqualTo(PATH)));

        connect("EAAG-token-novo", Instant.now());
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(okJson("{\"message_id\": \"m-1\"}")));

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);
        meta.verify(postRequestedFor(urlPathEqualTo(PATH)).withHeader("Authorization", equalTo("Bearer EAAG-token-novo")));
        assertThat(replyStatus()).isEqualTo("SENT");
    }

    @Test
    void aPermanentRefusalFailsTheLead() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(metaError(400, 10, "This message is sent outside of allowed window")));
        UUID reply = pendingReply("ana-id");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertThat(replyStatus()).isEqualTo("FAILED");
        assertThat(leadStatus()).isEqualTo("FAILED");
        assertThat(commentStatus()).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("select succeeded from message_logs", Boolean.class)).isFalse();
    }

    @Test
    void afterSevenDaysItFailsWithoutCallingMeta() throws Exception {
        UUID reply = pendingReply("ana-id");
        jdbc.update("update comment_events set commented_at = ?", Timestamp.from(Instant.now().minus(Duration.ofDays(8))));

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertThat(replyStatus()).isEqualTo("FAILED");
        meta.verify(0, postRequestedFor(urlPathEqualTo(PATH)));
    }

    @Test
    void theLastAttemptGivesUp() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(metaError(429, 4, "limit")));
        UUID reply = pendingReply("ana-id");

        assertThat(handler.handle(job(SYNCFORGE, reply, 8))).isInstanceOf(JobOutcome.Dead.class);

        assertThat(replyStatus()).isEqualTo("FAILED");
        assertThat(leadStatus()).isEqualTo("FAILED");
    }

    @Test
    void aReplyLeftSendingByACrashedWorkerBecomesUnknown() throws Exception {
        UUID reply = pendingReply("ana-id");
        jdbc.update("update private_replies set status = 'SENDING'");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertUnknown();
        meta.verify(0, postRequestedFor(urlPathEqualTo(PATH)));
    }

    @Test
    void theHourlyLimitPostponesWithoutSpendingAnAttempt() throws Exception {
        Instant oldest = Instant.now().minus(Duration.ofMinutes(50));
        for (int i = 0; i < HOURLY_LIMIT; i++) {
            pendingReply("pessoa-" + i);
        }
        jdbc.update("update private_replies set status = 'SENT', started_at = ?", Timestamp.from(oldest));
        UUID reply = pendingReply("ana-id");

        JobOutcome outcome = send(reply);

        assertThat(outcome).isInstanceOfSatisfying(JobOutcome.Postpone.class, postpone ->
                assertThat(postpone.runAt()).isBetween(oldest.plus(Duration.ofMinutes(59)), oldest.plus(Duration.ofMinutes(61))));
        assertThat(jdbc.queryForMap("select status, attempts from private_replies where id = ?", reply))
                .containsEntry("status", "PENDING").containsEntry("attempts", 0);
        meta.verify(0, postRequestedFor(urlPathEqualTo(PATH)));
    }

    @Test
    void anotherTenantCannotSendTheReply() throws Exception {
        UUID reply = pendingReply("ana-id");

        assertThat(handler.handle(job(OTHER_TENANT, reply, 1))).isInstanceOf(JobOutcome.Done.class);

        assertThat(replyStatus()).isEqualTo("PENDING");
        meta.verify(0, postRequestedFor(urlPathEqualTo(PATH)));
    }

    private void assertUnknown() {
        assertThat(replyStatus()).isEqualTo("UNKNOWN");
        assertThat(leadStatus()).isEqualTo("UNKNOWN");
        assertThat(commentStatus()).isEqualTo("FAILED");
    }

    private static ResponseDefinitionBuilder metaError(int status, int code, String message) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/json")
                .withBody("{\"error\": {\"message\": \"%s\", \"code\": %d}}".formatted(message, code));
    }

    private void connect(String token, Instant issuedAt) {
        connectAccount.execute(new ConnectAccountCommand(SYNCFORGE, TestData.IG_USER, TestData.USERNAME, token, issuedAt));
    }

    /** Comentário com a palavra, já processado: a DM espera na fila. */
    private UUID pendingReply(String authorId) {
        UUID event = jdbc.queryForObject("""
                insert into comment_events (tenant_id, instagram_account_id, comment_id, media_id, author_ig_id,
                                            author_username, text, commented_at, status)
                values (?, ?, ?, 'post-1', ?, 'ana', 'quero o operis', now(), 'RECEIVED')
                returning id
                """, UUID.class, SYNCFORGE.value(), account, "c-" + sequence.incrementAndGet(), authorId);
        processComment.execute(SYNCFORGE, event);
        return jdbc.queryForObject("select id from private_replies where comment_event_id = ?", UUID.class, event);
    }

    private JobOutcome send(UUID reply) throws Exception {
        return handler.handle(job(SYNCFORGE, reply, 1));
    }

    private Job job(TenantId tenant, UUID reply, int attempt) {
        return new Job(UUID.randomUUID(), tenant, "SEND_PRIVATE_REPLY",
                json.valueToTree(Map.of("privateReplyId", reply)), attempt, 8);
    }

    private String replyStatus() {
        return jdbc.queryForObject("select status from private_replies order by created_at desc limit 1", String.class);
    }

    private String leadStatus() {
        return jdbc.queryForObject("select status from leads order by created_at desc limit 1", String.class);
    }

    private String commentStatus() {
        return jdbc.queryForObject(
                "select status from comment_events where automation_id is not null order by received_at desc limit 1",
                String.class);
    }
}
