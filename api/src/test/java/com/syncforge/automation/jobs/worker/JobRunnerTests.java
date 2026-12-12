package com.syncforge.automation.jobs.worker;

import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.jobs.service.JobQueueService;
import com.syncforge.automation.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class JobRunnerTests {


    @Autowired
    JobQueueService queue;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    ApplicationContext context;

    @BeforeEach
    void cleanQueue() {
        jdbc.update("delete from jobs");
    }

    @Test
    void doneMarksJobDone() {
        run(job -> new JobOutcome.Done());

        assertThat(row()).containsEntry("status", "DONE").containsEntry("locked_until", null);
    }

    @Test
    void exceptionSchedulesRetryWithBackoff() {
        run(job -> {
            throw new IllegalStateException("graph api fora");
        });

        assertThat(row()).containsEntry("status", "READY").containsEntry("attempts", 1);
        assertThat(row().get("last_error")).asString().contains("IllegalStateException", "graph api fora");
        assertThat(runAt()).isCloseTo(Instant.now().plusSeconds(30), within(10, ChronoUnit.SECONDS));
    }

    @Test
    void errorSchedulesRetryLikeAnException() {
        run(job -> {
            throw new NoClassDefFoundError("classe ausente");
        });

        assertThat(row()).containsEntry("status", "READY");
        assertThat(row().get("last_error")).asString().contains("NoClassDefFoundError", "classe ausente");
    }

    @Test
    void nullOutcomeIsTreatedAsFailure() {
        run(job -> null);

        assertThat(row()).containsEntry("status", "READY");
        assertThat(row().get("last_error")).asString().contains("sem resultado");
    }

    @Test
    void exceptionOnLastAttemptGoesDead() {
        enqueue();
        jdbc.update("update jobs set max_attempts = 1");

        runClaimed(job -> {
            throw new IllegalStateException("falhou");
        });

        assertThat(row()).containsEntry("status", "DEAD");
        assertThat(row().get("last_error")).asString().contains("falhou");
    }

    @Test
    void postponeReschedulesWithoutConsumingAttempt() {
        Instant later = Instant.now().plusSeconds(600);

        run(job -> new JobOutcome.Postpone(later));

        assertThat(row()).containsEntry("status", "READY").containsEntry("attempts", 0);
        assertThat(runAt()).isCloseTo(later, within(1, ChronoUnit.SECONDS));
    }

    @Test
    void deadStoresReason() {
        run(job -> new JobOutcome.Dead("comentário apagado"));

        assertThat(row()).containsEntry("status", "DEAD").containsEntry("last_error", "comentário apagado");
    }

    @Test
    void missingHandlerIsTreatedAsFailure() {
        enqueue();

        new JobRunner(queue, List.of()).run(claim());

        assertThat(row()).containsEntry("status", "READY");
        assertThat(row().get("last_error")).asString().contains("sem handler para X");
    }

    @Test
    void logsCarryJobAndTenantIds() {
        var seen = new AtomicReference<Map<String, String>>();

        run(job -> {
            seen.set(MDC.getCopyOfContextMap());
            return new JobOutcome.Done();
        });

        assertThat(seen.get())
                .containsEntry("tenant_id", SYNCFORGE.value().toString())
                .containsEntry("job_id", row().get("id").toString());
        assertThat(MDC.get("job_id")).isNull();
    }

    @Test
    void workerIsAbsentByDefault() {
        assertThat(context.getBeansOfType(JobWorker.class)).isEmpty();
    }

    private void run(TestHandler.Body body) {
        enqueue();
        runClaimed(body);
    }

    private void runClaimed(TestHandler.Body body) {
        new JobRunner(queue, List.of(new TestHandler("X", body))).run(claim());
    }

    private void enqueue() {
        tx.executeWithoutResult(status -> queue.enqueue(SYNCFORGE, "X", Map.of(), Instant.now().minusSeconds(1)));
    }

    private Job claim() {
        return queue.claim(1, Duration.ofMinutes(5)).getFirst();
    }

    private Map<String, Object> row() {
        return jdbc.queryForMap("select * from jobs");
    }

    private Instant runAt() {
        return jdbc.queryForObject("select run_at from jobs", OffsetDateTime.class).toInstant();
    }
}
