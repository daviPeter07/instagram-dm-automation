package com.syncforge.automation.meta.usecase;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.InstagramPost;
import com.syncforge.automation.meta.MediaCatalog;
import com.syncforge.automation.meta.client.FetchedMedia;
import com.syncforge.automation.meta.client.GraphMedia;
import com.syncforge.automation.meta.dto.ConnectAccountCommand;
import com.syncforge.automation.meta.service.AccountConnectionService;
import com.syncforge.automation.meta.service.MediaCatalogService;
import com.syncforge.automation.meta.worker.SyncMediaJobHandler;
import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
class SyncMediaUseCaseTests {

    static final String IG_USER = "17841400000000000";
    static final String TOKEN = "IGAA-token-secreto";
    static final String MEDIA_PATH = "/v27.0/" + IG_USER + "/media";
    static final TenantId OTHER_TENANT = TenantId.of(UUID.fromString("00000000-0000-0000-0000-000000000002"));

    @RegisterExtension
    static WireMockExtension meta =
            WireMockExtension.newInstance().options(WireMockConfiguration.options().dynamicPort()).build();

    @DynamicPropertySource
    static void pointToFakeMeta(DynamicPropertyRegistry registry) {
        registry.add("app.meta.graph-api.base-url", meta::baseUrl);
        registry.add("app.meta.graph-api.read-timeout", () -> "500ms");
    }

    @Autowired
    SyncMediaJobHandler handler;

    @Autowired
    ConnectInstagramAccountUseCase connectAccount;

    @Autowired
    AccountConnectionService connections;

    @Autowired
    MediaCatalog catalog;

    @Autowired
    MediaCatalogService catalogService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    @BeforeEach
    void connect() {
        clean();
        connectAccount.execute(command(TOKEN, Instant.now().minus(Duration.ofDays(2))));
    }

    @AfterEach
    void clean() {
        jdbc.update("delete from jobs");
        jdbc.update("delete from instagram_media");
        jdbc.update("delete from instagram_accounts");
        jdbc.update("delete from tenants where id = ?", OTHER_TENANT.value());
    }

    @Test
    void connectingTheAccountRequestsTheFirstSync() {
        assertThat(pendingSyncs()).isEqualTo(1);
    }

    @Test
    void readsEveryPageAndSendsTokenOnlyInTheHeader() throws Exception {
        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "Operis", "VIDEO"), "cursor-2"))));
        meta.stubFor(page("cursor-2").willReturn(okJson(page(item("2", "Promoção", "IMAGE"), null))));

        assertThat(sync()).isInstanceOf(JobOutcome.Done.class);

        assertThat(catalog.findPosts(SYNCFORGE)).extracting(InstagramPost::mediaId).containsExactlyInAnyOrder("1", "2");
        meta.verify(2, getRequestedFor(urlPathEqualTo(MEDIA_PATH))
                .withHeader("Authorization", equalTo("Bearer " + TOKEN))
                .withQueryParam("access_token", absent()));
    }

    @Test
    void storesWhatThePanelNeeds() throws Exception {
        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "Comente OPERIS", "VIDEO"), null))));

        sync();

        InstagramPost post = catalog.findPosts(SYNCFORGE).getFirst();
        assertThat(post.caption()).isEqualTo("Comente OPERIS");
        assertThat(post.mediaType()).isEqualTo("VIDEO");
        assertThat(post.imageUrl()).isEqualTo("https://cdn.example/thumb-1.jpg");
        assertThat(post.permalink()).isEqualTo("https://www.instagram.com/p/1/");
        assertThat(post.publishedAt()).isEqualTo(Instant.parse("2026-12-01T12:00:00Z"));
        assertThat(catalog.findAccount(SYNCFORGE).orElseThrow().lastSyncedAt()).isNotNull();
    }

    @Test
    void missingCaptionAndImagesAreAccepted() throws Exception {
        meta.stubFor(firstPage().willReturn(okJson("""
                {"data": [{"id": "1", "media_type": "VIDEO", "permalink": "https://www.instagram.com/reel/1/",
                           "timestamp": "2026-12-01T12:00:00+0000"}]}
                """)));

        sync();

        InstagramPost post = catalog.findPosts(SYNCFORGE).getFirst();
        assertThat(post.caption()).isNull();
        assertThat(post.imageUrl()).isNull();
    }

    @Test
    void secondSyncUpdatesWithoutDuplicating() throws Exception {
        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "antes", "IMAGE"), null))));
        sync();
        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "depois", "IMAGE"), null))));

        sync();

        assertThat(catalog.findPosts(SYNCFORGE)).singleElement()
                .extracting(InstagramPost::caption).isEqualTo("depois");
    }

    @Test
    void deletedPostLeavesTheListAndComesBackIfRestored() throws Exception {
        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "a", "IMAGE"), null))));
        sync();
        meta.stubFor(firstPage().willReturn(okJson("{\"data\": []}")));
        sync();

        assertThat(catalog.findPosts(SYNCFORGE)).isEmpty();
        assertThat(catalog.findKnownMediaIds(SYNCFORGE, Set.of("1", "9"))).containsExactly("1");

        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "a", "IMAGE"), null))));
        sync();

        assertThat(catalog.findPosts(SYNCFORGE)).hasSize(1);
    }

    /** Duas buscas podem correr juntas: a de hora em hora e a do botão. */
    @Test
    void olderSyncFinishingLastDoesNotHideANewPost() {
        UUID accountId = jdbc.queryForObject("select id from instagram_accounts", UUID.class);
        Instant older = Instant.now();
        Instant newer = older.plusSeconds(5);

        catalogService.store(SYNCFORGE, accountId, fetched("1", "2"), newer);
        catalogService.store(SYNCFORGE, accountId, fetched("1"), older);

        assertThat(catalog.findPosts(SYNCFORGE)).extracting(InstagramPost::mediaId).containsExactlyInAnyOrder("1", "2");
    }

    @Test
    void failureOnTheSecondPageRemovesNothing() throws Exception {
        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "a", "IMAGE"), "cursor-2"))));
        meta.stubFor(page("cursor-2").willReturn(okJson(page(item("2", "b", "IMAGE"), null))));
        sync();
        meta.stubFor(page("cursor-2").willReturn(aResponse().withStatus(500)));

        assertThatSyncFails();

        assertThat(catalog.findPosts(SYNCFORGE)).hasSize(2);
    }

    @Test
    void invalidTokenDisconnectsWithoutLeakingIt() throws Exception {
        meta.stubFor(firstPage().willReturn(error(400, 190, "Malformed access token " + TOKEN)));

        JobOutcome outcome = sync();

        assertThat(outcome).isInstanceOfSatisfying(JobOutcome.Dead.class,
                dead -> assertThat(dead.reason()).contains("Malformed").doesNotContain(TOKEN));
        var account = catalog.findAccount(SYNCFORGE).orElseThrow();
        assertThat(account.connected()).isFalse();
        assertThat(account.lastError()).contains("Malformed").doesNotContain(TOKEN);
    }

    @Test
    void tokenReplacedDuringTheSyncIsNotDisconnected() {
        UUID accountId = jdbc.queryForObject("select id from instagram_accounts", UUID.class);
        byte[] refused = jdbc.queryForObject("select access_token_encrypted from instagram_accounts", byte[].class);
        connectAccount.execute(command("IGAA-novo", Instant.now().minus(Duration.ofDays(1))));

        connections.disconnect(SYNCFORGE, accountId, refused, "token vencido");

        assertThat(catalog.findAccount(SYNCFORGE).orElseThrow().connected()).isTrue();
    }

    @Test
    void rateLimitAndTimeoutAreRetriedAndKeepTheAccountConnected() throws Exception {
        meta.stubFor(firstPage().willReturn(error(429, 4, "Application request limit reached for " + TOKEN)));
        assertThatSyncFails();

        meta.stubFor(firstPage().willReturn(okJson("{\"data\": []}").withFixedDelay(1500)));
        assertThatSyncFails();

        assertThat(catalog.findAccount(SYNCFORGE).orElseThrow().connected()).isTrue();
    }

    @Test
    void pendingSyncIsNotRequestedTwiceButADelayedRetryDoesNotBlock() {
        jdbc.update("delete from jobs");

        catalog.requestSync(SYNCFORGE);
        catalog.requestSync(SYNCFORGE);
        assertThat(pendingSyncs()).isEqualTo(1);

        jdbc.update("update jobs set run_at = now() + interval '30 minutes'");
        catalog.requestSync(SYNCFORGE);
        assertThat(pendingSyncs()).isEqualTo(2);
    }

    @Test
    void anotherTenantNeverSeesNorSyncsThisAccount() throws Exception {
        jdbc.update("insert into tenants (id, slug, name) values (?, 'outro', 'Outro')", OTHER_TENANT.value());
        meta.stubFor(firstPage().willReturn(okJson(page(item("1", "a", "IMAGE"), null))));
        sync();

        assertThat(catalog.findPosts(OTHER_TENANT)).isEmpty();
        assertThat(catalog.findAccount(OTHER_TENANT)).isEmpty();
        assertThat(catalog.findKnownMediaIds(OTHER_TENANT, Set.of("1"))).isEmpty();

        meta.resetRequests();
        assertThat(handler.handle(job(OTHER_TENANT))).isInstanceOf(JobOutcome.Dead.class);
        meta.verify(0, getRequestedFor(urlPathEqualTo(MEDIA_PATH)));
    }

    private JobOutcome sync() throws Exception {
        return handler.handle(job(SYNCFORGE));
    }

    private void assertThatSyncFails() {
        assertThat(catchThrowable(this::sync))
                .isInstanceOf(RuntimeException.class)
                .satisfies(e -> assertThat(String.valueOf(e.getMessage())).doesNotContain(TOKEN));
    }

    private Job job(TenantId tenant) {
        UUID accountId = jdbc.queryForObject("select id from instagram_accounts", UUID.class);
        return new Job(UUID.randomUUID(), tenant, handler.type(),
                json.valueToTree(Map.of("accountId", accountId)), 1, 8);
    }

    private int pendingSyncs() {
        return jdbc.queryForObject("select count(*) from jobs where type = 'SYNC_MEDIA'", Integer.class);
    }

    private static ConnectAccountCommand command(String token, Instant issuedAt) {
        return new ConnectAccountCommand(SYNCFORGE, IG_USER, "syncforge.company", token, issuedAt);
    }

    private static FetchedMedia fetched(String... ids) {
        List<GraphMedia> items = List.of(ids).stream()
                .map(id -> new GraphMedia(id, null, "IMAGE", null, null, "https://www.instagram.com/p/" + id, Instant.now()))
                .toList();
        return new FetchedMedia(items, true);
    }

    private static MappingBuilder firstPage() {
        return get(urlPathEqualTo(MEDIA_PATH)).withQueryParam("after", absent());
    }

    private static MappingBuilder page(String cursor) {
        return get(urlPathEqualTo(MEDIA_PATH)).withQueryParam("after", equalTo(cursor));
    }

    private static String item(String id, String caption, String type) {
        return """
                {"id": "%1$s", "caption": "%2$s", "media_type": "%3$s",
                 "media_url": "https://cdn.example/media-%1$s", "thumbnail_url": "https://cdn.example/thumb-%1$s.jpg",
                 "permalink": "https://www.instagram.com/p/%1$s/", "timestamp": "2026-12-01T12:00:00+0000"}
                """.formatted(id, caption, type);
    }

    private static String page(String items, String nextCursor) {
        String paging = nextCursor == null
                ? "{\"cursors\": {\"after\": \"fim\"}}"
                : "{\"cursors\": {\"after\": \"%s\"}, \"next\": \"https://graph.instagram.com/x?access_token=%s\"}"
                        .formatted(nextCursor, TOKEN);
        return "{\"data\": [%s], \"paging\": %s}".formatted(items, paging);
    }

    private static ResponseDefinitionBuilder error(int status, int code, String message) {
        return aResponse().withStatus(status).withHeader("Content-Type", "application/json").withBody(
                "{\"error\": {\"message\": \"%s\", \"type\": \"OAuthException\", \"code\": %d}}".formatted(message, code));
    }
}
