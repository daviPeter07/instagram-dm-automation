package com.syncforge.automation.jobs.worker;

import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;

import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.jobs.JobQueue;
import com.syncforge.automation.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@TestPropertySource(properties = {
    "app.worker.enabled=true",
    "app.worker.concurrency=2",
    "app.worker.poll-interval=50ms",
    "app.worker.release-interval=100ms"
})
@Import(JobWorkerTests.Handlers.class)
class JobWorkerTests {

    static final AtomicInteger RUNNING = new AtomicInteger();
    static final AtomicInteger MAX_RUNNING = new AtomicInteger();

    @Autowired
    JobQueue queue;

    @Autowired
    JobWorker worker;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate tx;

    @BeforeEach
    void cleanQueue() {
        jdbc.update("delete from jobs");
        MAX_RUNNING.set(0);
    }

    @Test
    void enabledWorkerProcessesEnqueuedJob() throws Exception {
        enqueue("SLOW");

        awaitDone(1);
    }

    @Test
    void neverRunsMoreThanConcurrency() throws Exception {
        for (int i = 0; i < 6; i++) {
            enqueue("SLOW");
        }

        awaitDone(6);
        assertThat(MAX_RUNNING).hasValue(2);
    }

    @Test
    void recoversJobAbandonedByDeadWorker() throws Exception {
        tx.executeWithoutResult(status -> {
            UUID id = queue.enqueue(SYNCFORGE, "SLOW", Map.of());
            jdbc.update("""
                    update jobs set status = 'RUNNING', attempts = 1, locked_until = now() - interval '1 minute'
                    where id = ?""", id);
        });

        awaitDone(1);
    }

    @Test
    void stopWaitsForRunningJobAndWorkerCanRestart() throws Exception {
        enqueue("SLOW");
        await(() -> RUNNING.get() == 1);

        worker.stop();

        assertThat(worker.isRunning()).isFalse();
        assertThat(done()).isEqualTo(1);

        enqueue("SLOW");
        worker.start();
        awaitDone(2);
    }

    private void enqueue(String type) {
        tx.executeWithoutResult(status -> queue.enqueue(SYNCFORGE, type, Map.of()));
    }

    private int done() {
        return jdbc.queryForObject("select count(*) from jobs where status = 'DONE'", Integer.class);
    }

    private void awaitDone(int expected) throws InterruptedException {
        await(() -> done() == expected);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        Instant deadline = Instant.now().plusSeconds(5);
        while (!condition.getAsBoolean()) {
            assertThat(Instant.now()).as("tempo esgotado").isBefore(deadline);
            Thread.sleep(Duration.ofMillis(20));
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Handlers {

        @Bean
        JobHandler slow() {
            return new TestHandler("SLOW", job -> {
                MAX_RUNNING.accumulateAndGet(RUNNING.incrementAndGet(), Math::max);
                try {
                    Thread.sleep(200);
                } finally {
                    RUNNING.decrementAndGet();
                }
                return new JobOutcome.Done();
            });
        }
    }
}
