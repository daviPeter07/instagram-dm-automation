package com.syncforge.automation.jobs.worker;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.service.JobQueueService;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Busca jobs na fila de tempos em tempos e roda cada um numa virtual thread.
 *
 * <p>Ao fechar, deixa de buscar e espera os jobs em andamento. O que não terminar a tempo volta
 * para a fila quando o lease vencer.
 */
class PollingLoop implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(PollingLoop.class);
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(20);

    private final JobQueueService queue;
    private final JobRunner runner;
    private final WorkerProperties properties;

    private final Semaphore slots;
    private final CountDownLatch closing = new CountDownLatch(1);
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Thread thread = Thread.ofPlatform().name("job-poller").unstarted(this::loop);

    private Instant nextRelease = Instant.EPOCH;

    PollingLoop(JobQueueService queue, JobRunner runner, WorkerProperties properties) {
        this.queue = queue;
        this.runner = runner;
        this.properties = properties;
        this.slots = new Semaphore(properties.concurrency());
    }

    void start() {
        thread.start();
    }

    @Override
    public void close() {
        Instant deadline = Instant.now().plus(SHUTDOWN_TIMEOUT);
        closing.countDown();
        try {
            thread.join(SHUTDOWN_TIMEOUT);
            executor.shutdown();
            long remaining = Duration.between(Instant.now(), deadline).toMillis();
            if (!executor.awaitTermination(remaining, TimeUnit.MILLISECONDS)) {
                log.warn("Ainda há jobs rodando; eles voltam para a fila quando o lease vencer");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void loop() {
        try {
            do {
                poll();
            } while (!closing.await(properties.pollInterval().toMillis(), TimeUnit.MILLISECONDS));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void poll() {
        try {
            releaseExpiredJobs();
            startReadyJobs();
        } catch (Throwable e) { // se esta thread morrer, a fila para em silêncio
            log.error("Falha ao buscar jobs; nova tentativa em {}", properties.pollInterval(), e);
        }
    }

    private void releaseExpiredJobs() {
        Instant now = Instant.now();
        if (now.isBefore(nextRelease)) {
            return;
        }
        nextRelease = now.plus(properties.releaseInterval());
        int released = queue.releaseExpired();
        if (released > 0) {
            log.warn("{} job(s) com lease vencido retirados de execução", released);
        }
    }

    private void startReadyJobs() {
        int free = slots.availablePermits();
        if (free > 0) {
            queue.claim(free, properties.lease()).forEach(this::startJob);
        }
    }

    private void startJob(Job job) {
        slots.acquireUninterruptibly();
        executor.execute(() -> {
            try {
                runner.run(job);
            } catch (Throwable e) {
                log.error("Resultado do job {} não foi gravado; o lease vai devolvê-lo à fila", job.id(), e);
            } finally {
                slots.release();
            }
        });
    }
}
