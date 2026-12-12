package com.syncforge.automation.jobs.service;

import static com.syncforge.automation.support.TestTenants.SYNCFORGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.support.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class JobQueueServiceTests {

    static final Duration LEASE = Duration.ofMinutes(5);
    static final Duration EXPIRED = Duration.ofSeconds(-1);

    @Autowired
    JobQueueService queue;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate tx;

    @BeforeEach
    void cleanQueue() {
        jdbc.update("delete from jobs");
    }

    @Test
    void enqueueOutsideTransactionFails() {
        assertThatThrownBy(() -> queue.enqueue(SYNCFORGE, "X", Map.of()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void rolledBackTransactionLeavesNoJob() {
        tx.executeWithoutResult(status -> {
            queue.enqueue(SYNCFORGE, "X", Map.of());
            status.setRollbackOnly();
        });

        assertThat(jdbc.queryForObject("select count(*) from jobs", Integer.class)).isZero();
    }

    @Test
    void claimReturnsPayloadAndTenant() {
        UUID id = enqueue(Instant.now().minusSeconds(1));

        Job job = claimOne(LEASE);

        assertThat(job.id()).isEqualTo(id);
        assertThat(job.tenantId()).isEqualTo(SYNCFORGE);
        assertThat(job.type()).isEqualTo("X");
        assertThat(job.payload().get("comment").asString()).isEqualTo("c-1");
        assertThat(job.attempts()).isEqualTo(1);
        assertThat(job.maxAttempts()).isEqualTo(8);
    }

    @Test
    void claimSkipsFutureJobs() {
        enqueue(Instant.now().plusSeconds(3600));

        assertThat(queue.claim(10, LEASE)).isEmpty();
    }

    @Test
    void concurrentClaimsNeverShareAJob() throws Exception {
        for (int i = 0; i < 50; i++) {
            enqueue(Instant.now().minusSeconds(1));
        }
        var barrier = new CyclicBarrier(2);
        Callable<List<UUID>> drain = () -> {
            barrier.await();
            List<UUID> mine = new ArrayList<>();
            for (List<Job> batch = queue.claim(10, LEASE); !batch.isEmpty(); batch = queue.claim(10, LEASE)) {
                batch.forEach(job -> mine.add(job.id()));
            }
            return mine;
        };

        List<UUID> claimed = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (var result : executor.invokeAll(List.of(drain, drain))) {
                claimed.addAll(result.get());
            }
        }

        assertThat(claimed).hasSize(50).doesNotHaveDuplicates();
    }

    @Test
    void expiredLeaseIsReleased() {
        enqueue(Instant.now().minusSeconds(1));
        Job job = claimOne(EXPIRED);

        assertThat(queue.releaseExpired()).isEqualTo(1);

        assertThat(status(job)).isEqualTo("READY");
        assertThat(claimOne(LEASE).attempts()).isEqualTo(2);
    }

    @Test
    void activeLeaseIsNotReleased() {
        enqueue(Instant.now().minusSeconds(1));
        claimOne(LEASE);

        assertThat(queue.releaseExpired()).isZero();
    }

    @Test
    void expiredLeaseOnLastAttemptGoesDead() {
        enqueue(Instant.now().minusSeconds(1));
        jdbc.update("update jobs set max_attempts = 1");
        Job job = claimOne(EXPIRED);

        queue.releaseExpired();

        assertThat(status(job)).isEqualTo("DEAD");
    }

    @Test
    void staleWorkerCannotCompleteReclaimedJob() {
        enqueue(Instant.now().minusSeconds(1));
        Job stale = claimOne(EXPIRED);
        queue.releaseExpired();
        Job current = claimOne(LEASE);

        assertThat(queue.complete(stale)).isFalse();
        assertThat(status(current)).isEqualTo("RUNNING");
        assertThat(queue.complete(current)).isTrue();
        assertThat(status(current)).isEqualTo("DONE");
    }

    @Test
    void postponeDoesNotConsumeAttempt() {
        enqueue(Instant.now().minusSeconds(1));

        queue.postpone(claimOne(LEASE), Instant.now().minusSeconds(1));

        assertThat(claimOne(LEASE).attempts()).isEqualTo(1);
    }

    private UUID enqueue(Instant runAt) {
        return tx.execute(status -> queue.enqueue(SYNCFORGE, "X", Map.of("comment", "c-1"), runAt));
    }

    private Job claimOne(Duration lease) {
        List<Job> jobs = queue.claim(1, lease);
        assertThat(jobs).hasSize(1);
        return jobs.getFirst();
    }

    private String status(Job job) {
        return jdbc.queryForObject("select status from jobs where id = ?", String.class, job.id());
    }
}
