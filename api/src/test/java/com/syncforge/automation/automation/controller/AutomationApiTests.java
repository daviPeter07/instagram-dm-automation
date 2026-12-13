package com.syncforge.automation.automation.controller;

import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.syncforge.automation.support.IntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
@AutoConfigureMockMvc
class AutomationApiTests {

    static final UUID OTHER_TENANT = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    @BeforeEach
    void accountWithTwoPosts() {
        clean();
        insertAccount(SYNCFORGE.value(), "ig-1", "post-1", "post-2");
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from jobs");
        jdbc.update("delete from automations");
        jdbc.update("delete from instagram_media");
        jdbc.update("delete from instagram_accounts");
        jdbc.update("delete from tenants where id = ?", OTHER_TENANT);
    }

    @Test
    void createsAndReadsAnAutomationForOnePost() throws Exception {
        String id = create(request());

        mvc.perform(get("/api/automations/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Operis"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.keywords", contains("eu quero", "operis")))
                .andExpect(jsonPath("$.mediaIds", contains("post-1")))
                .andExpect(jsonPath("$.publicReplies", contains("Te mandei no direct!")))
                .andExpect(jsonPath("$.whatsappNumber").value("5592999999999"))
                .andExpect(jsonPath("$.utmCampaign").doesNotExist());
        mvc.perform(get("/api/automations")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void postsShowTheirOwnKeywords() throws Exception {
        create(request());
        create(request(Map.of("name", "Geral", "target", "ALL_MEDIA", "mediaIds", List.of(), "keywords", List.of("info"))));

        mvc.perform(get("/api/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.username").value("syncforge.company"))
                .andExpect(jsonPath("$.account.connected").value(true))
                .andExpect(jsonPath("$.posts", hasSize(2)))
                .andExpect(jsonPath("$.posts[?(@.mediaId=='post-1')].automations[0].keywords[1]").value("operis"))
                .andExpect(jsonPath("$.posts[?(@.mediaId=='post-2')].automations[0]").isEmpty())
                .andExpect(jsonPath("$.generalAutomations[0].name").value("Geral"));
    }

    @Test
    void postsWithoutAccountSaySo() throws Exception {
        clean();

        mvc.perform(get("/api/posts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").doesNotExist())
                .andExpect(jsonPath("$.posts", hasSize(0)));
        send(post("/api/automations"), request(Map.of("target", "ALL_MEDIA", "mediaIds", List.of())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("Conecte")));
    }

    @Test
    void syncIsQueued() throws Exception {
        mvc.perform(post("/api/posts/sync")).andExpect(status().isAccepted());

        assertThat(jdbc.queryForObject("select count(*) from jobs where type = 'SYNC_MEDIA'", Integer.class)).isOne();
    }

    @Test
    void updateReplacesEverything() throws Exception {
        String id = create(request());

        send(put("/api/automations/{id}", id),
                request(Map.of("name", "Novo", "keywords", List.of("operis", "novo"), "mediaIds", List.of("post-2"), "active", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Novo"))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.keywords", contains("novo", "operis")))
                .andExpect(jsonPath("$.mediaIds", contains("post-2")));
    }

    @Test
    void createsAnAutomationWithoutPublicReplies() throws Exception {
        Map<String, Object> body = request();
        body.remove("publicReplies");

        String id = create(body);

        mvc.perform(get("/api/automations/{id}", id)).andExpect(jsonPath("$.publicReplies", hasSize(0)));
    }

    @Test
    void acceptsAnEmptyListOfPublicReplies() throws Exception {
        create(request(Map.of("publicReplies", List.of())));
    }

    @Test
    void stillRejectsMoreThanThreePublicReplies() throws Exception {
        expectError(request(Map.of("publicReplies", List.of("a", "b", "c", "d"))), "publicReplies");
    }

    @Test
    void invalidFieldsAreReportedByName() throws Exception {
        expectError(request(Map.of("name", " ")), "name");
        expectError(request(Map.of("keywords", List.of())), "keywords");
        expectError(request(Map.of("keywords", List.of("\u0301"))), "keywords");
        expectError(request(Map.of("publicReplies", List.of("a", "b", "c", "d"))), "publicReplies");
        expectError(request(Map.of("productUrl", "http://syncforge.com")), "productUrl");
        expectError(request(Map.of("productUrl", "https://")), "productUrl");
        expectError(request(Map.of("whatsappNumber", "+55 92 9999-9999")), "whatsappNumber");
        expectError(request(Map.of("mediaIds", List.of())), "mediaIds");
        expectError(request(Map.of("mediaIds", List.of("de-outra-conta"))), "mediaIds");
    }

    @Test
    void finalMessageMustFitTheMetaLimit() throws Exception {
        Map<String, Object> onlyText = new HashMap<>(Map.of("productUrl", "", "whatsappNumber", "", "whatsappMessage", ""));

        onlyText.put("dmText", "a".repeat(1000));
        send(post("/api/automations"), request(onlyText)).andExpect(status().isCreated());

        jdbc.update("delete from automations");
        onlyText.put("dmText", "a".repeat(1001));
        expectError(request(onlyText), "dmText");
        onlyText.put("dmText", "a".repeat(980) + "{username}");
        expectError(request(onlyText), "dmText");
        // O texto cabe sozinho, mas não com o link.
        expectError(request(Map.of("dmText", "a".repeat(990))), "dmText");
    }

    @Test
    void sameKeywordCannotBeActiveTwiceInTheSamePost() throws Exception {
        create(request());

        expectError(request(Map.of("keywords", List.of("OPERÍS"), "mediaIds", List.of("post-2", "post-1"))), "keywords");
        create(request(Map.of("keywords", List.of("operis"), "mediaIds", List.of("post-2"))));
        create(request(Map.of("keywords", List.of("operis"), "target", "ALL_MEDIA", "mediaIds", List.of())));
        expectError(request(Map.of("keywords", List.of("operis"), "target", "ALL_MEDIA", "mediaIds", List.of())), "keywords");
    }

    @Test
    void pausedAutomationOnlyConflictsWhenActivated() throws Exception {
        String first = create(request());
        String second = create(request(Map.of("active", false)));

        send(patch("/api/automations/{id}/status", second), Map.of("active", true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("keywords"));

        send(patch("/api/automations/{id}/status", first), Map.of("active", false)).andExpect(status().isOk());
        send(patch("/api/automations/{id}/status", second), Map.of()).andExpect(status().isBadRequest());
        send(patch("/api/automations/{id}/status", second), Map.of("active", true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void automationOfADeletedPostCanStillBeEdited() throws Exception {
        String id = create(request());
        jdbc.update("update instagram_media set removed_at = now() where media_id = 'post-1'");

        send(put("/api/automations/{id}", id), request(Map.of("name", "Renomeada"))).andExpect(status().isOk());
    }

    @Test
    void previewIsWhatThePersonReceives() throws Exception {
        send(post("/api/automations/dm-preview"), Map.of("dmText", "Oi, {username}! 🔥", "productUrl", "https://a.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("Oi, maria! 🔥\n\nhttps://a.com"))
                .andExpect(jsonPath("$.bytes").value(4 + 30 + 2 + 4 + 2 + 13))
                .andExpect(jsonPath("$.maxBytes").value(1000));
        send(post("/api/automations/dm-preview"), Map.of()).andExpect(status().isOk());
    }

    @Test
    void anotherTenantsAutomationDoesNotExist() throws Exception {
        String id = create(request());
        jdbc.update("insert into tenants (id, slug, name) values (?, 'outro', 'Outro')", OTHER_TENANT);
        UUID otherAccount = insertAccount(OTHER_TENANT, "ig-2", "post-9");
        jdbc.update("update automations set tenant_id = ?, instagram_account_id = ?", OTHER_TENANT, otherAccount);

        mvc.perform(get("/api/automations/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(get("/api/automations")).andExpect(jsonPath("$", hasSize(0)));
        send(put("/api/automations/{id}", id), request()).andExpect(status().isNotFound());
        send(patch("/api/automations/{id}/status", id), Map.of("active", false)).andExpect(status().isNotFound());
        expectError(request(Map.of("mediaIds", List.of("post-9"))), "mediaIds");
        // A palavra ativa no outro tenant não bloqueia este.
        create(request());
    }

    private String create(Map<String, Object> body) throws Exception {
        String response = send(post("/api/automations"), body)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asString();
    }

    private void expectError(Map<String, Object> body, String field) throws Exception {
        send(post("/api/automations"), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private static Map<String, Object> request() {
        return request(Map.of());
    }

    private static Map<String, Object> request(Map<String, ?> changes) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", "Operis");
        body.put("active", true);
        body.put("matchType", "CONTAINS");
        body.put("target", "SPECIFIC_MEDIA");
        body.put("mediaIds", List.of("post-1"));
        body.put("keywords", List.of("OPERIS", " Operís ", "eu quero"));
        body.put("publicReplies", List.of("Te mandei no direct!"));
        body.put("dmText", "Oi, {username}! Mensagem automática da SyncForge.");
        body.put("productUrl", "https://syncforge.com/operis");
        body.put("whatsappNumber", "5592999999999");
        body.put("whatsappMessage", "Quero saber do Operis");
        body.put("utmSource", "instagram");
        body.put("utmCampaign", "");
        body.putAll(changes);
        return body;
    }

    private UUID insertAccount(UUID tenant, String igUserId, String... mediaIds) {
        UUID account = jdbc.queryForObject("""
                insert into instagram_accounts
                  (tenant_id, ig_user_id, username, access_token_encrypted, token_issued_at, token_expires_at, status)
                values (?, ?, 'syncforge.company', '\\x00', now(), now() + interval '60 days', 'ACTIVE')
                returning id
                """, UUID.class, tenant, igUserId);
        for (String mediaId : mediaIds) {
            jdbc.update("""
                    insert into instagram_media
                      (tenant_id, instagram_account_id, media_id, media_type, permalink, published_at, synced_at)
                    values (?, ?, ?, 'IMAGE', 'https://www.instagram.com/p/x/', now(), now())
                    """, tenant, account, mediaId);
        }
        return account;
    }
}
