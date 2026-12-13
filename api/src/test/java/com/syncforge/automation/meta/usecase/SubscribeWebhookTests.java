package com.syncforge.automation.meta.usecase;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.dto.ConnectAccountCommand;
import com.syncforge.automation.meta.worker.SubscribeWebhookJobHandler;
import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.support.TestData;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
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
class SubscribeWebhookTests {

    static final String TOKEN = "EAAG-token-secreto";
    static final String PATH = "/v27.0/" + TestData.IG_USER + "/subscribed_apps";

    @RegisterExtension
    static WireMockExtension meta =
            WireMockExtension.newInstance().options(WireMockConfiguration.options().dynamicPort()).build();

    @DynamicPropertySource
    static void pointToFakeMeta(DynamicPropertyRegistry registry) {
        registry.add("app.meta.graph-api.base-url", meta::baseUrl);
    }

    @Autowired
    ConnectInstagramAccountUseCase connectAccount;

    @Autowired
    SubscribeWebhookJobHandler handler;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    @BeforeEach
    void connect() {
        TestData.clean(jdbc);
        connectAccount.execute(new ConnectAccountCommand(
                SYNCFORGE, TestData.IG_USER, TestData.USERNAME, TOKEN, Instant.now().minus(Duration.ofDays(1))));
    }

    @AfterEach
    void cleanUp() {
        TestData.clean(jdbc);
    }

    @Test
    void connectingTheAccountQueuesTheSubscription() {
        assertThat(jdbc.queryForObject("select count(*) from jobs where type = 'SUBSCRIBE_WEBHOOK'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void subscribesTheAccountToComments() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(okJson("{\"success\": true}")));

        assertThat(handler.handle(job())).isInstanceOf(JobOutcome.Done.class);

        meta.verify(postRequestedFor(urlPathEqualTo(PATH))
                .withQueryParam("subscribed_fields", equalTo("comments"))
                .withHeader("Authorization", equalTo("Bearer " + TOKEN)));
    }

    @Test
    void aRefusedTokenDisconnectsTheAccountAndStops() throws Exception {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\": {\"message\": \"Error validating access token\", \"code\": 190}}")));

        assertThat(handler.handle(job())).isInstanceOf(JobOutcome.Dead.class);

        assertThat(jdbc.queryForObject("select status from instagram_accounts", String.class)).isEqualTo("DISCONNECTED");
    }

    @Test
    void otherErrorsAreTriedAgainWithoutTheToken() {
        meta.stubFor(post(urlPathEqualTo(PATH)).willReturn(aResponse().withStatus(400)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"error\": {\"message\": \"Webhook not configured for " + TOKEN + "\", \"code\": 100}}")));

        Throwable error = catchThrowable(() -> handler.handle(job()));

        assertThat(error).isInstanceOf(RuntimeException.class);
        assertThat(error.getMessage()).doesNotContain(TOKEN).contains("100");
    }

    private Job job() {
        UUID accountId = jdbc.queryForObject("select id from instagram_accounts", UUID.class);
        return new Job(UUID.randomUUID(), SYNCFORGE, "SUBSCRIBE_WEBHOOK",
                json.valueToTree(Map.of("accountId", accountId)), 1, 8);
    }
}
