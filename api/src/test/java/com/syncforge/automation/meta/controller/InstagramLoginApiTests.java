package com.syncforge.automation.meta.controller;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.syncforge.automation.meta.service.TokenCipher;
import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.support.TestData;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class InstagramLoginApiTests {

    static final String SECRET = "segredo-do-app-de-teste";
    static final String REDIRECT = "https://teste.exemplo/oauth/meta/callback";
    static final String PANEL = "http://painel.teste/conta?instagram=";
    static final String CODE = "codigo-de-uso-unico";
    static final String TOKEN = "EAAB-token-do-usuario-do-sistema";
    static final String TOKEN_PATH = "/v27.0/oauth/access_token";
    static final String ACCOUNTS_PATH = "/v27.0/me/assigned_instagram_accounts";
    static final UUID OTHER_TENANT = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @RegisterExtension
    static WireMockExtension meta =
            WireMockExtension.newInstance().options(WireMockConfiguration.options().dynamicPort()).build();

    @DynamicPropertySource
    static void pointToFakeMeta(DynamicPropertyRegistry registry) {
        registry.add("app.meta.graph-api.base-url", meta::baseUrl);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    @Autowired
    TokenCipher cipher;

    @BeforeEach
    void cleanBefore() {
        TestData.clean(jdbc);
    }

    @AfterEach
    void cleanAfter() {
        TestData.clean(jdbc);
    }

    @Test
    void loginUrlCarriesTheConfigurationAndAFreshState() throws Exception {
        URI url = loginUrl();

        assertThat(url.getScheme()).isEqualTo("https");
        assertThat(url.getHost()).isEqualTo("www.facebook.com");
        assertThat(url.getPath()).isEqualTo("/dialog/oauth");
        var params = UriComponentsBuilder.fromUri(url).build(true).getQueryParams();
        assertThat(params.getFirst("client_id")).isEqualTo("1234567890");
        assertThat(params.getFirst("config_id")).isEqualTo("987654321");
        assertThat(params.getFirst("response_type")).isEqualTo("code");
        assertThat(params.getFirst("override_default_response_type")).isEqualTo("true");
        assertThat(decode(params.getFirst("redirect_uri"))).isEqualTo(REDIRECT);
        assertThat(params.getFirst("state")).hasSizeGreaterThanOrEqualTo(40);
        assertThat(params).doesNotContainKey("scope");
    }

    @Test
    void eachLoginGetsItsOwnStateStoredOnlyAsAHash() throws Exception {
        String first = state(loginUrl());
        String second = state(loginUrl());

        assertThat(first).isNotEqualTo(second);
        assertThat(jdbc.queryForObject("select count(*) from oauth_states", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from oauth_states where state_hash = ?", Integer.class,
                (Object) sha256(first))).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from oauth_states where state_hash = ?", Integer.class,
                (Object) first.getBytes(StandardCharsets.UTF_8))).isZero();
    }

    @Test
    void connectsTheAccountWithATokenThatNeverExpires() throws Exception {
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\", \"token_type\": \"bearer\"}"));
        metaLists("{\"data\": [{\"id\": \"" + TestData.IG_USER + "\", \"username\": \"syncforge.company\"}]}");

        callback(state(loginUrl()), CODE).andExpect(redirectTo("conectado"));

        Map<String, Object> account = jdbc.queryForMap("select * from instagram_accounts");
        assertThat(account).containsEntry("tenant_id", SYNCFORGE.value())
                .containsEntry("ig_user_id", TestData.IG_USER)
                .containsEntry("username", "syncforge.company")
                .containsEntry("status", "ACTIVE")
                .containsEntry("token_expires_at", null);
        assertThat(cipher.decrypt((byte[]) account.get("access_token_encrypted"))).isEqualTo(TOKEN);
        assertThat(jdbc.queryForList("select type from jobs", String.class))
                .contains("SYNC_MEDIA", "SUBSCRIBE_WEBHOOK");
        meta.verify(getRequestedFor(urlPathEqualTo(TOKEN_PATH))
                .withQueryParam("client_id", equalTo("1234567890"))
                .withQueryParam("client_secret", equalTo(SECRET))
                .withQueryParam("redirect_uri", equalTo(REDIRECT))
                .withQueryParam("code", equalTo(CODE)));
        meta.verify(getRequestedFor(urlPathEqualTo(ACCOUNTS_PATH))
                .withQueryParam("fields", equalTo("id,username"))
                .withHeader("Authorization", equalTo("Bearer " + TOKEN)));
    }

    @Test
    void aTokenWithAnExpiryKeepsIt() throws Exception {
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\", \"expires_in\": 5184000}"));
        metaLists("{\"data\": [{\"id\": \"" + TestData.IG_USER + "\", \"username\": \"syncforge.company\"}]}");

        callback(state(loginUrl()), CODE).andExpect(redirectTo("conectado"));

        Instant expiresAt = jdbc.queryForObject("select token_expires_at from instagram_accounts", Timestamp.class)
                .toInstant();
        assertThat(expiresAt).isBetween(
                Instant.now().plus(Duration.ofDays(59)), Instant.now().plus(Duration.ofDays(61)));
    }

    @Test
    void reconnectingBringsADisconnectedAccountBack() throws Exception {
        TestData.account(jdbc, SYNCFORGE.value(), TestData.IG_USER, cipher.encrypt("token-velho"));
        jdbc.update("update instagram_accounts set status = 'DISCONNECTED', last_error = 'token recusado'");
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\"}"));
        metaLists("{\"data\": [{\"id\": \"" + TestData.IG_USER + "\", \"username\": \"syncforge.company\"}]}");

        callback(state(loginUrl()), CODE).andExpect(redirectTo("conectado"));

        Map<String, Object> account = jdbc.queryForMap("select * from instagram_accounts");
        assertThat(account).containsEntry("status", "ACTIVE").containsEntry("last_error", null);
        assertThat(cipher.decrypt((byte[]) account.get("access_token_encrypted"))).isEqualTo(TOKEN);
    }

    @Test
    void aStateWorksOnlyOnce() throws Exception {
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\"}"));
        metaLists("{\"data\": [{\"id\": \"" + TestData.IG_USER + "\", \"username\": \"syncforge.company\"}]}");
        String state = state(loginUrl());

        callback(state, CODE).andExpect(redirectTo("conectado"));
        callback(state, CODE).andExpect(redirectTo("erro&motivo=link-vencido"));

        meta.verify(1, getRequestedFor(urlPathEqualTo(TOKEN_PATH)));
    }

    @Test
    void anUnknownStateNeverReachesMeta() throws Exception {
        loginUrl();

        callback("estado-inventado", CODE).andExpect(redirectTo("erro&motivo=link-vencido"));

        meta.verify(0, anyRequestedFor(anyUrl()));
        assertThat(jdbc.queryForObject("select count(*) from instagram_accounts", Integer.class)).isZero();
    }

    @Test
    void anExpiredStateIsRefused() throws Exception {
        String state = state(loginUrl());
        jdbc.update("update oauth_states set expires_at = now() - interval '1 second'");

        callback(state, CODE).andExpect(redirectTo("erro&motivo=link-vencido"));

        meta.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void aCallbackWithoutParametersGoesBackWithAnError() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/oauth/meta/callback"))
                .andExpect(redirectTo("erro&motivo=link-vencido"));
    }

    @Test
    void cancellingAtMetaGoesBackAsCancelled() throws Exception {
        String state = state(loginUrl());

        mvc.perform(MockMvcRequestBuilders.get("/oauth/meta/callback")
                        .param("error", "access_denied")
                        .param("error_reason", "user_denied")
                        .param("state", state))
                .andExpect(redirectTo("cancelado"));

        meta.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void aRefusedCodeGoesBackWithAnErrorAndLeavesNoSecretInTheLog(CapturedOutput output) throws Exception {
        metaAccepts(aResponse().withStatus(400).withHeader("Content-Type", "application/json").withBody(
                "{\"error\": {\"message\": \"Invalid code " + CODE + " for secret " + SECRET + "\", \"code\": 100}}"));

        callback(state(loginUrl()), CODE).andExpect(redirectTo("erro&motivo=meta-recusou"));

        assertThat(output.getAll()).contains("Login do Instagram").doesNotContain(CODE).doesNotContain(SECRET);
        assertThat(jdbc.queryForObject("select count(*) from instagram_accounts", Integer.class)).isZero();
    }

    @Test
    void loginWithoutAnyInstagramAccountGoesBackWithAnError(CapturedOutput output) throws Exception {
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\"}"));
        metaLists("{\"data\": []}");

        callback(state(loginUrl()), CODE).andExpect(redirectTo("erro&motivo=sem-conta"));

        assertThat(output.getAll()).doesNotContain(TOKEN);
    }

    @Test
    void anAccountOfAnotherTenantIsLeftAlone() throws Exception {
        jdbc.update("insert into tenants (id, slug, name) values (?, 'outro', 'Outro')", OTHER_TENANT);
        TestData.account(jdbc, OTHER_TENANT, TestData.IG_USER, cipher.encrypt("token-do-outro"));
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\"}"));
        metaLists("{\"data\": [{\"id\": \"" + TestData.IG_USER + "\", \"username\": \"syncforge.company\"}]}");

        callback(state(loginUrl()), CODE).andExpect(redirectTo("erro&motivo=conta-de-outro"));

        byte[] stored = jdbc.queryForObject("select access_token_encrypted from instagram_accounts", byte[].class);
        assertThat(cipher.decrypt(stored)).isEqualTo("token-do-outro");
    }

    @Test
    void aFailureWhileSavingStillGoesBackToThePanel() throws Exception {
        // Token gravado com outra chave e mais novo que o do login: ler o token gravado falha.
        TestData.account(jdbc, SYNCFORGE.value(), TestData.IG_USER, new byte[] {1, 2, 3});
        jdbc.update("update instagram_accounts set token_issued_at = now() + interval '1 day'");
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\"}"));
        metaLists("{\"data\": [{\"id\": \"" + TestData.IG_USER + "\", \"username\": \"syncforge.company\"}]}");

        callback(state(loginUrl()), CODE).andExpect(redirectTo("erro&motivo=nao-gravou"));
    }

    @Test
    void oneAccountFailingDoesNotHideTheOthers() throws Exception {
        TestData.account(jdbc, SYNCFORGE.value(), TestData.IG_USER, new byte[] {1, 2, 3});
        jdbc.update("update instagram_accounts set token_issued_at = now() + interval '1 day'");
        metaAccepts(okJson("{\"access_token\": \"" + TOKEN + "\"}"));
        metaLists("{\"data\": [{\"id\": \"" + TestData.IG_USER + "\", \"username\": \"syncforge.company\"},"
                + " {\"id\": \"17841400000000099\", \"username\": \"syncforge.loja\"}]}");

        callback(state(loginUrl()), CODE).andExpect(redirectTo("conectado"));

        assertThat(jdbc.queryForObject(
                "select status from instagram_accounts where ig_user_id = '17841400000000099'", String.class))
                .isEqualTo("ACTIVE");
    }

    private URI loginUrl() throws Exception {
        String body = mvc.perform(post("/api/instagram/login"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return URI.create(json.readTree(body).get("url").asString());
    }

    private static String state(URI url) {
        return UriComponentsBuilder.fromUri(url).build(true).getQueryParams().getFirst("state");
    }

    private org.springframework.test.web.servlet.ResultActions callback(String state, String code) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/oauth/meta/callback")
                .param("code", code)
                .param("state", state));
    }

    private static org.springframework.test.web.servlet.ResultMatcher redirectTo(String outcome) {
        return result -> {
            status().isFound().match(result);
            header().string("Location", PANEL + outcome).match(result);
        };
    }

    private static void metaAccepts(com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder response) {
        meta.stubFor(get(urlPathEqualTo(TOKEN_PATH)).willReturn(response));
    }

    private static void metaLists(String body) {
        meta.stubFor(get(urlPathEqualTo(ACCOUNTS_PATH)).willReturn(okJson(body)));
    }

    private static String decode(String value) {
        return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static byte[] sha256(String value) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.US_ASCII));
    }
}
