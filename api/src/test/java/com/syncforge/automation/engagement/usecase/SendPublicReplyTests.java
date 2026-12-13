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
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.syncforge.automation.automation.AutomationMatcher;
import com.syncforge.automation.engagement.service.PublicReplyStore;
import com.syncforge.automation.engagement.worker.SendPrivateReplyJobHandler;
import com.syncforge.automation.engagement.worker.SendPublicReplyJobHandler;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.dto.ConnectAccountCommand;
import com.syncforge.automation.meta.usecase.ConnectInstagramAccountUseCase;
import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.support.TestData;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
class SendPublicReplyTests {

    static final String TOKEN = "EAAG-token-secreto";
    static final String DM_PATH = "/v27.0/" + TestData.IG_USER + "/messages";
    static final String REPLY_PATH = "/v27.0/c-1/replies";
    static final TenantId OTHER_TENANT = TenantId.of(UUID.fromString("00000000-0000-0000-0000-000000000002"));

    @RegisterExtension
    static WireMockExtension meta =
            WireMockExtension.newInstance().options(WireMockConfiguration.options().dynamicPort()).build();

    @DynamicPropertySource
    static void fakeMeta(DynamicPropertyRegistry registry) {
        registry.add("app.meta.graph-api.base-url", meta::baseUrl);
        registry.add("app.meta.graph-api.read-timeout", () -> "500ms");
    }

    @Autowired
    SendPrivateReplyJobHandler dmHandler;

    @Autowired
    SendPublicReplyJobHandler handler;

    @Autowired
    ProcessCommentUseCase processComment;

    @Autowired
    PublicReplyStore store;

    @Autowired
    AutomationMatcher matcher;

    @Autowired
    ConnectInstagramAccountUseCase connectAccount;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    UUID account;
    UUID automation;

    @BeforeEach
    void accountWithAnAutomation() {
        TestData.clean(jdbc);
        connectAccount.execute(new ConnectAccountCommand(
                SYNCFORGE, TestData.IG_USER, TestData.USERNAME, TOKEN, Instant.now().minus(Duration.ofDays(1))));
        account = jdbc.queryForObject("select id from instagram_accounts", UUID.class);
        automation = TestData.automation(jdbc, SYNCFORGE.value(), account, "Operis", "CONTAINS", "operis");
        replyWith("array['Te chamei no direct, {username}!']");
    }

    @AfterEach
    void cleanUp() {
        TestData.clean(jdbc);
    }

    @Test
    void aSentDmQueuesTheReplyWithTheUsername() throws Exception {
        dmSucceeds();

        sendDm();

        assertThat(jdbc.queryForMap("select status, text from public_replies"))
                .containsEntry("status", "PENDING")
                .containsEntry("text", "Te chamei no direct, ana!");
        assertThat(jdbc.queryForObject("select count(*) from jobs where type = 'SEND_PUBLIC_REPLY'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void anAutomationWithoutReplyTextOnlySendsTheDm() throws Exception {
        replyWith("'{}'");
        dmSucceeds();

        sendDm();

        assertThat(jdbc.queryForObject("select count(*) from public_replies", Integer.class)).isZero();
    }

    @Test
    void aFailedDmGetsNoReply() throws Exception {
        meta.stubFor(post(urlPathEqualTo(DM_PATH)).willReturn(metaError(400, 10, "outside of allowed window")));

        sendDm();

        assertThat(jdbc.queryForObject("select count(*) from public_replies", Integer.class)).isZero();
    }

    @Test
    void aDmWithAnUnknownResultGetsNoReply() throws Exception {
        meta.stubFor(post(urlPathEqualTo(DM_PATH)).willReturn(metaError(500, 2, "Service temporarily unavailable")));

        sendDm();

        assertThat(jdbc.queryForObject("select count(*) from public_replies", Integer.class)).isZero();
    }

    @Test
    void repliesToTheCommentAndRecordsIt() throws Exception {
        UUID reply = pendingReply();
        meta.stubFor(post(urlPathEqualTo(REPLY_PATH)).willReturn(okJson("{\"id\": \"resposta-1\"}")));

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        meta.verify(postRequestedFor(urlPathEqualTo(REPLY_PATH))
                .withHeader("Authorization", equalTo("Bearer " + TOKEN))
                .withRequestBody(equalToJson("{\"message\": \"Te chamei no direct, ana!\"}")));
        assertThat(jdbc.queryForMap("""
                        select status, attempts, reply_comment_id, sent_at is not null as dated from public_replies
                        """))
                .containsEntry("status", "SENT").containsEntry("attempts", 1)
                .containsEntry("reply_comment_id", "resposta-1").containsEntry("dated", true);
        assertThat(jdbc.queryForMap("""
                        select succeeded, request_summary::text as summary from message_logs where kind = 'PUBLIC_REPLY'
                        """))
                .containsEntry("succeeded", true)
                .satisfies(row -> assertThat((String) row.get("summary")).contains("c-1").doesNotContain("direct"));
        assertThat(jdbc.queryForObject("select status from comment_events", String.class)).isEqualTo("REPLIED");
    }

    @Test
    void sendingAgainAfterSuccessDoesNotCallMeta() throws Exception {
        UUID reply = pendingReply();
        meta.stubFor(post(urlPathEqualTo(REPLY_PATH)).willReturn(okJson("{\"id\": \"resposta-1\"}")));

        send(reply);
        send(reply);

        meta.verify(1, postRequestedFor(urlPathEqualTo(REPLY_PATH)));
    }

    @Test
    void aRefusalFailsOnlyTheReply() throws Exception {
        UUID reply = pendingReply();
        meta.stubFor(post(urlPathEqualTo(REPLY_PATH)).willReturn(metaError(400, 100, "Comment does not exist")));

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertThat(replyStatus()).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("select last_error from public_replies", String.class)).contains("100");
        assertThat(jdbc.queryForObject("select status from comment_events", String.class)).isEqualTo("REPLIED");
        assertThat(jdbc.queryForObject("select status from leads", String.class)).isEqualTo("CONTACTED");
    }

    @Test
    void anAmbiguousAnswerIsNeverSentAgain() throws Exception {
        UUID reply = pendingReply();
        meta.stubFor(post(urlPathEqualTo(REPLY_PATH)).willReturn(metaError(500, 2, "Service temporarily unavailable")));

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);
        send(reply);

        assertThat(replyStatus()).isEqualTo("UNKNOWN");
        meta.verify(1, postRequestedFor(urlPathEqualTo(REPLY_PATH)));
    }

    @Test
    void aRateLimitIsTriedAgain() throws Exception {
        UUID reply = pendingReply();
        meta.stubFor(post(urlPathEqualTo(REPLY_PATH)).willReturn(metaError(429, 4, "Application request limit reached")));

        assertThat(catchThrowable(() -> send(reply))).isNotNull();

        assertThat(replyStatus()).isEqualTo("PENDING");
    }

    @Test
    void theLastAttemptGivesUp() throws Exception {
        UUID reply = pendingReply();
        meta.stubFor(post(urlPathEqualTo(REPLY_PATH)).willReturn(metaError(429, 4, "limit")));

        assertThat(handler.handle(job(SYNCFORGE, reply, 8))).isInstanceOf(JobOutcome.Dead.class);

        assertThat(replyStatus()).isEqualTo("FAILED");
    }

    @Test
    void aRefusedTokenWaitsForTheAccountToComeBack() throws Exception {
        UUID reply = pendingReply();
        meta.stubFor(post(urlPathEqualTo(REPLY_PATH)).willReturn(metaError(400, 190, "Error validating " + TOKEN)));

        JobOutcome outcome = send(reply);

        assertThat(outcome).isInstanceOf(JobOutcome.Postpone.class);
        assertThat(replyStatus()).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select status from instagram_accounts", String.class)).isEqualTo("DISCONNECTED");
        assertThat(jdbc.queryForObject("select last_error from public_replies", String.class)).doesNotContain(TOKEN);
    }

    @Test
    void aReplyLeftSendingByACrashedWorkerBecomesUnknown() throws Exception {
        UUID reply = pendingReply();
        jdbc.update("update public_replies set status = 'SENDING', started_at = now()");

        assertThat(send(reply)).isInstanceOf(JobOutcome.Done.class);

        assertThat(replyStatus()).isEqualTo("UNKNOWN");
        meta.verify(0, postRequestedFor(urlPathEqualTo(REPLY_PATH)));
    }

    @Test
    void repliesStuckSendingAreReleased() {
        pendingReply();
        jdbc.update("update public_replies set status = 'SENDING', started_at = now() - interval '31 minutes'");

        assertThat(store.releaseStuckSends()).isEqualTo(1);

        assertThat(replyStatus()).isEqualTo("UNKNOWN");
    }

    @Test
    void anotherTenantCannotSendTheReply() throws Exception {
        UUID reply = pendingReply();

        assertThat(handler.handle(job(OTHER_TENANT, reply, 1))).isInstanceOf(JobOutcome.Done.class);

        assertThat(replyStatus()).isEqualTo("PENDING");
        meta.verify(0, postRequestedFor(urlPathEqualTo(REPLY_PATH)));
    }

    @Test
    void eachReplyIsDrawnFromTheAutomationTexts() {
        replyWith("array['Primeira, {username}', 'Segunda, {username}', 'Terceira, {username}']");

        Set<String> drawn = new HashSet<>();
        for (int i = 0; i < 60; i++) {
            drawn.add(matcher.composePublicReply(SYNCFORGE, automation, "ana").orElseThrow());
        }

        assertThat(drawn).containsExactlyInAnyOrder("Primeira, ana", "Segunda, ana", "Terceira, ana");
        assertThat(matcher.composePublicReply(SYNCFORGE, UUID.randomUUID(), "ana")).isEmpty();
    }

    /** DM enviada; a resposta no comentário fica pendente, esperando o job. */
    private UUID pendingReply() {
        dmSucceeds();
        try {
            sendDm();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return jdbc.queryForObject("select id from public_replies", UUID.class);
    }

    private void sendDm() throws Exception {
        UUID event = jdbc.queryForObject("""
                insert into comment_events (tenant_id, instagram_account_id, comment_id, media_id, author_ig_id,
                                            author_username, text, commented_at, status)
                values (?, ?, 'c-1', 'post-1', 'ana-id', 'ana', 'quero o operis', now(), 'RECEIVED')
                returning id
                """, UUID.class, SYNCFORGE.value(), account);
        processComment.execute(SYNCFORGE, event);
        UUID dm = jdbc.queryForObject("select id from private_replies where comment_event_id = ?", UUID.class, event);
        dmHandler.handle(new Job(UUID.randomUUID(), SYNCFORGE, "SEND_PRIVATE_REPLY",
                json.valueToTree(Map.of("privateReplyId", dm)), 1, 8));
    }

    private void dmSucceeds() {
        meta.stubFor(post(urlPathEqualTo(DM_PATH)).willReturn(okJson("{\"message_id\": \"m-1\"}")));
    }

    private void replyWith(String texts) {
        jdbc.update("update automations set public_reply_texts = " + texts + " where id = ?", automation);
    }

    private JobOutcome send(UUID reply) throws Exception {
        return handler.handle(job(SYNCFORGE, reply, 1));
    }

    private Job job(TenantId tenant, UUID reply, int attempt) {
        return new Job(UUID.randomUUID(), tenant, "SEND_PUBLIC_REPLY",
                json.valueToTree(Map.of("publicReplyId", reply)), attempt, 8);
    }

    private String replyStatus() {
        return jdbc.queryForObject("select status from public_replies", String.class);
    }

    private static ResponseDefinitionBuilder metaError(int status, int code, String message) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/json")
                .withBody("{\"error\": {\"message\": \"%s\", \"code\": %d}}".formatted(message, code));
    }
}
