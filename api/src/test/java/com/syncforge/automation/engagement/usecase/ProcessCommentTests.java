package com.syncforge.automation.engagement.usecase;

import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;

import com.syncforge.automation.engagement.worker.ProcessCommentJobHandler;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.support.IntegrationTest;
import com.syncforge.automation.support.TestData;
import com.syncforge.automation.tenancy.TenantId;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class ProcessCommentTests {

    static final TenantId OTHER_TENANT = TenantId.of(UUID.fromString("00000000-0000-0000-0000-000000000002"));

    @Autowired
    ProcessCommentJobHandler handler;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JsonMapper json;

    final AtomicInteger sequence = new AtomicInteger();
    UUID account;

    @BeforeEach
    void account() {
        TestData.clean(jdbc);
        account = TestData.account(jdbc, SYNCFORGE.value(), TestData.IG_USER, new byte[] {0});
    }

    @AfterEach
    void cleanUp() {
        TestData.clean(jdbc);
    }

    @Test
    void aMatchingCommentRegistersTheLeadAndQueuesTheDm() throws Exception {
        UUID operis = automation("Operis", "CONTAINS", "operis");
        UUID event = comment("post-1", "ana-id", "Quero o OPERIS!");

        assertThat(process(event)).isInstanceOf(JobOutcome.Done.class);

        assertThat(jdbc.queryForMap("select status, automation_id from comment_events where id = ?", event))
                .containsEntry("status", "MATCHED").containsEntry("automation_id", operis);
        assertThat(jdbc.queryForMap("select automation_id, author_ig_id, author_username, origin_media_id, status from leads"))
                .containsEntry("automation_id", operis).containsEntry("author_ig_id", "ana-id")
                .containsEntry("author_username", "ana").containsEntry("origin_media_id", "post-1")
                .containsEntry("status", "PENDING");
        assertThat(jdbc.queryForMap("select status, instagram_account_id, comment_event_id from private_replies"))
                .containsEntry("status", "PENDING").containsEntry("instagram_account_id", account)
                .containsEntry("comment_event_id", event);
        assertThat(jobs("SEND_PRIVATE_REPLY")).isEqualTo(1);
    }

    @Test
    void thePostAutomationWinsOverTheGeneralOne() throws Exception {
        automation("Geral", "CONTAINS", "operis");
        UUID onThePost = automation("Do post", "CONTAINS", "operis", "post-1");

        process(comment("post-1", "ana-id", "operis"));

        assertThat(jdbc.queryForObject("select automation_id from leads", UUID.class)).isEqualTo(onThePost);
    }

    @Test
    void theGeneralAutomationAnswersOtherPosts() throws Exception {
        UUID general = automation("Geral", "CONTAINS", "operis");
        automation("Do post", "CONTAINS", "operis", "post-1");

        process(comment("post-2", "ana-id", "operis"));

        assertThat(jdbc.queryForObject("select automation_id from leads", UUID.class)).isEqualTo(general);
    }

    @Test
    void aPausedAutomationDoesNotAnswer() throws Exception {
        UUID operis = automation("Operis", "CONTAINS", "operis");
        jdbc.update("update automations set status = 'PAUSED' where id = ?", operis);
        UUID event = comment("post-1", "ana-id", "operis");

        process(event);

        assertIgnored(event);
        assertThat(count("leads")).isZero();
    }

    @Test
    void aCommentWithoutTheKeywordIsIgnored() throws Exception {
        automation("Operis", "CONTAINS", "operis");
        UUID event = comment("post-1", "ana-id", "que lindo");

        process(event);

        assertIgnored(event);
        assertThat(jobs("SEND_PRIVATE_REPLY")).isZero();
    }

    @Test
    void thePersonOnlyGetsTheDmOncePerAutomation() throws Exception {
        UUID operis = automation("Operis", "CONTAINS", "operis");
        UUID first = comment("post-1", "ana-id", "operis");
        UUID second = comment("post-2", "ana-id", "operis de novo");

        process(first);
        process(second);

        assertThat(count("leads")).isEqualTo(1);
        assertThat(count("private_replies")).isEqualTo(1);
        assertThat(jdbc.queryForMap("select status, automation_id, reason is not null as explained from comment_events where id = ?", second))
                .containsEntry("status", "IGNORED").containsEntry("automation_id", operis).containsEntry("explained", true);
    }

    @Test
    void thePersonCommentingTwiceAtTheSameTimeGetsOneDm() throws Exception {
        automation("Operis", "CONTAINS", "operis");
        UUID first = comment("post-1", "ana-id", "operis");
        UUID second = comment("post-2", "ana-id", "operis");

        try (var executor = Executors.newFixedThreadPool(2)) {
            List<Callable<JobOutcome>> runs = List.of(() -> process(first), () -> process(second));
            for (var run : executor.invokeAll(runs)) {
                assertThat(run.get()).isInstanceOf(JobOutcome.Done.class);
            }
        }

        assertThat(count("leads")).isEqualTo(1);
        assertThat(count("private_replies")).isEqualTo(1);
        assertThat(jobs("SEND_PRIVATE_REPLY")).isEqualTo(1);
    }

    @Test
    void eachAutomationSendsItsOwnDm() throws Exception {
        automation("Operis", "CONTAINS", "operis");
        automation("SIGEM", "CONTAINS", "sigem");

        process(comment("post-1", "ana-id", "operis"));
        process(comment("post-1", "ana-id", "sigem"));

        assertThat(count("leads")).isEqualTo(2);
        assertThat(count("private_replies")).isEqualTo(2);
    }

    @Test
    void runningTheSameJobAgainDoesNotDuplicate() throws Exception {
        automation("Operis", "CONTAINS", "operis");
        UUID event = comment("post-1", "ana-id", "operis");

        process(event);
        process(event);

        assertThat(count("private_replies")).isEqualTo(1);
        assertThat(jobs("SEND_PRIVATE_REPLY")).isEqualTo(1);
    }

    @Test
    void aCommentOlderThanSevenDaysIsIgnored() throws Exception {
        automation("Operis", "CONTAINS", "operis");
        UUID event = comment("post-1", "ana-id", "operis");
        jdbc.update("update comment_events set commented_at = ? where id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(8))), event);

        process(event);

        assertIgnored(event);
        assertThat(count("leads")).isZero();
    }

    @Test
    void anotherTenantCannotProcessTheComment() throws Exception {
        automation("Operis", "CONTAINS", "operis");
        UUID event = comment("post-1", "ana-id", "operis");

        handler.handle(job(OTHER_TENANT, event));

        assertThat(jdbc.queryForObject("select status from comment_events where id = ?", String.class, event))
                .isEqualTo("RECEIVED");
        assertThat(count("leads")).isZero();
    }

    private void assertIgnored(UUID event) {
        Map<String, Object> row = jdbc.queryForMap(
                "select status, reason is not null as explained from comment_events where id = ?", event);
        assertThat(row).containsEntry("status", "IGNORED").containsEntry("explained", true);
    }

    private UUID automation(String name, String matchType, String keyword, String... mediaIds) {
        return TestData.automation(jdbc, SYNCFORGE.value(), account, name, matchType, keyword, mediaIds);
    }

    private UUID comment(String mediaId, String authorId, String text) {
        return jdbc.queryForObject("""
                insert into comment_events (tenant_id, instagram_account_id, comment_id, media_id, author_ig_id,
                                            author_username, text, commented_at, status)
                values (?, ?, ?, ?, ?, 'ana', ?, now(), 'RECEIVED')
                returning id
                """, UUID.class, SYNCFORGE.value(), account, "c-" + sequence.incrementAndGet(), mediaId, authorId, text);
    }

    private JobOutcome process(UUID event) throws Exception {
        return handler.handle(job(SYNCFORGE, event));
    }

    private Job job(TenantId tenant, UUID event) {
        return new Job(UUID.randomUUID(), tenant, "PROCESS_COMMENT",
                json.valueToTree(Map.of("commentEventId", event)), 1, 8);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private int jobs(String type) {
        return jdbc.queryForObject("select count(*) from jobs where type = ?", Integer.class, type);
    }
}
