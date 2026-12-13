package com.syncforge.automation.meta.controller;

import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.support.TestData;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
@AutoConfigureMockMvc
class WebhookApiTests {

    static final String SECRET = "segredo-do-app-de-teste";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    UUID account;

    @BeforeEach
    void connectedAccount() {
        TestData.clean(jdbc);
        account = TestData.account(jdbc, SYNCFORGE.value(), TestData.IG_USER, new byte[] {0});
    }

    @AfterEach
    void cleanUp() {
        TestData.clean(jdbc);
    }

    @Test
    void answersTheChallengeWhenTheVerifyTokenMatches() throws Exception {
        mvc.perform(get("/webhooks/meta")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "senha-do-webhook-de-teste")
                        .param("hub.challenge", "1158201444"))
                .andExpect(status().isOk())
                .andExpect(content().string("1158201444"));
    }

    @Test
    void refusesTheChallengeWithAnotherVerifyToken() throws Exception {
        mvc.perform(get("/webhooks/meta")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "outra")
                        .param("hub.challenge", "1158201444"))
                .andExpect(status().isForbidden());
    }

    @Test
    void storesASignedCommentAndQueuesIt() throws Exception {
        String body = webhook(comment("c-1", "post-1", "ana-id", "ana", "Quero o OPERIS!"));

        send(body).andExpect(status().isOk());

        Map<String, Object> event = jdbc.queryForMap("""
                select tenant_id, instagram_account_id, comment_id, media_id, author_ig_id, author_username, text,
                       status, commented_at is not null as dated
                from comment_events
                """);
        assertThat(event).containsEntry("tenant_id", SYNCFORGE.value())
                .containsEntry("instagram_account_id", account)
                .containsEntry("comment_id", "c-1")
                .containsEntry("media_id", "post-1")
                .containsEntry("author_ig_id", "ana-id")
                .containsEntry("author_username", "ana")
                .containsEntry("text", "Quero o OPERIS!")
                .containsEntry("status", "RECEIVED")
                .containsEntry("dated", true);
        assertThat(jobs("PROCESS_COMMENT")).isEqualTo(1);
        assertThat(count("webhook_payloads")).isEqualTo(1);
    }

    @Test
    void readsTheBusinessLoginFormatTheSameWay() throws Exception {
        String value = comment("c-1", "post-1", "ana-id", "ana", "quero").replace("\"comment_id\"", "\"id\"");

        send(webhook(value)).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select comment_id from comment_events", String.class)).isEqualTo("c-1");
    }

    @Test
    void readsANotificationWithoutTheEntryList() throws Exception {
        // Formato do botão "Testar" do painel da Meta.
        String body = """
                {"field": "comments", "value": %s}""".formatted(comment("c-1", "post-1", "ana-id", "ana", "quero"));

        send(body).andExpect(status().isOk());

        assertThat(count("webhook_payloads")).isEqualTo(1);
    }

    @Test
    void refusesAWrongSignature() throws Exception {
        String body = webhook(comment("c-1", "post-1", "ana-id", "ana", "quero"));

        mvc.perform(post("/webhooks/meta").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("X-Hub-Signature-256", "sha256=" + sign(body, "outro-segredo")))
                .andExpect(status().isForbidden());

        assertThat(count("webhook_payloads")).isZero();
        assertThat(count("comment_events")).isZero();
    }

    @Test
    void refusesAMissingSignature() throws Exception {
        mvc.perform(post("/webhooks/meta").contentType(MediaType.APPLICATION_JSON)
                        .content(webhook(comment("c-1", "post-1", "ana-id", "ana", "quero"))))
                .andExpect(status().isForbidden());

        assertThat(count("webhook_payloads")).isZero();
    }

    @Test
    void refusesABodyChangedAfterSigning() throws Exception {
        String body = webhook(comment("c-1", "post-1", "ana-id", "ana", "quero"));
        String signature = sign(body, SECRET);

        mvc.perform(post("/webhooks/meta").contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("quero", "querO"))
                        .header("X-Hub-Signature-256", "sha256=" + signature))
                .andExpect(status().isForbidden());

        assertThat(count("comment_events")).isZero();
    }

    @Test
    void refusesABodyLargerThanOneMegabyte() throws Exception {
        String body = webhook(comment("c-1", "post-1", "ana-id", "ana", "x".repeat(1_100_000)));

        send(body).andExpect(status().isPayloadTooLarge());

        assertThat(count("webhook_payloads")).isZero();
    }

    @Test
    void queuesEachCommentOfABatch() throws Exception {
        send(webhook(comment("c-1", "post-1", "ana-id", "ana", "quero"), comment("c-2", "post-1", "bia-id", "bia", "eu")))
                .andExpect(status().isOk());

        assertThat(count("comment_events")).isEqualTo(2);
        assertThat(jobs("PROCESS_COMMENT")).isEqualTo(2);
    }

    @Test
    void theSameWebhookTwiceKeepsOneEventAndOneJob() throws Exception {
        String body = webhook(comment("c-1", "post-1", "ana-id", "ana", "quero"));

        send(body).andExpect(status().isOk());
        send(body).andExpect(status().isOk());

        assertThat(count("comment_events")).isEqualTo(1);
        assertThat(jobs("PROCESS_COMMENT")).isEqualTo(1);
    }

    @Test
    void theSameWebhookAtTheSameTimeKeepsOneEventAndOneJob() throws Exception {
        String body = webhook(comment("c-1", "post-1", "ana-id", "ana", "quero"));
        Callable<Integer> delivery = () -> send(body).andReturn().getResponse().getStatus();

        try (var executor = Executors.newFixedThreadPool(4)) {
            for (var result : executor.invokeAll(List.of(delivery, delivery, delivery, delivery))) {
                assertThat(result.get()).isEqualTo(200);
            }
        }

        assertThat(count("comment_events")).isEqualTo(1);
        assertThat(jobs("PROCESS_COMMENT")).isEqualTo(1);
    }

    @Test
    void skipsItemsWithoutTextOrAuthorAndKeepsTheRest() throws Exception {
        String withoutText = comment("c-1", "post-1", "ana-id", "ana", "x").replace(", \"text\": \"x\"", "");
        String withoutAuthor = comment("c-2", "post-1", "bia-id", "bia", "quero")
                .replace("\"from\": {\"id\": \"bia-id\", \"username\": \"bia\"}, ", "");

        send(webhook(withoutText, withoutAuthor, comment("c-3", "post-1", "caio-id", "caio", "quero")))
                .andExpect(status().isOk());

        assertThat(jdbc.queryForList("select comment_id from comment_events", String.class)).containsExactly("c-3");
    }

    @Test
    void ignoresCommentsMadeByTheAccountItself() throws Exception {
        send(webhook(comment("c-1", "post-1", "outro-id", TestData.USERNAME, "quero"))).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("select status from comment_events", String.class)).isEqualTo("IGNORED");
        assertThat(jobs("PROCESS_COMMENT")).isZero();
    }

    @Test
    void acknowledgesCommentsOfAnUnknownAccount() throws Exception {
        send(webhookFor("17840000000000999", comment("c-1", "post-1", "ana-id", "ana", "quero")))
                .andExpect(status().isOk());

        assertThat(count("comment_events")).isZero();
        assertThat(count("webhook_payloads")).isEqualTo(1);
    }

    @Test
    void ignoresOtherWebhookFields() throws Exception {
        String body = """
                {"object": "instagram", "entry": [{"id": "%s", "time": 1765630000, "changes": [
                  {"field": "mentions", "value": {"media_id": "post-1", "comment_id": "c-1"}}]}]}"""
                .formatted(TestData.IG_USER);

        send(body).andExpect(status().isOk());

        assertThat(count("comment_events")).isZero();
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post("/webhooks/meta").contentType(MediaType.APPLICATION_JSON).content(body)
                .header("X-Hub-Signature-256", "sha256=" + sign(body, SECRET)));
    }

    private static String webhook(String... values) {
        return webhookFor(TestData.IG_USER, values);
    }

    private static String webhookFor(String igUserId, String... values) {
        StringBuilder changes = new StringBuilder();
        for (String value : values) {
            changes.append(changes.isEmpty() ? "" : ", ").append("{\"field\": \"comments\", \"value\": ").append(value).append('}');
        }
        return """
                {"object": "instagram", "entry": [{"id": "%s", "time": 1765630000, "changes": [%s]}]}"""
                .formatted(igUserId, changes);
    }

    /** Formato do login unificado, como na documentação da Meta. */
    private static String comment(String commentId, String mediaId, String authorId, String username, String text) {
        return """
                {"from": {"id": "%s", "username": "%s"}, "comment_id": "%s", "text": "%s", \
                "media": {"id": "%s", "media_product_type": "FEED"}}"""
                .formatted(authorId, username, commentId, text, mediaId);
    }

    private static String sign(String body, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private int jobs(String type) {
        return jdbc.queryForObject("select count(*) from jobs where type = ?", Integer.class, type);
    }
}
