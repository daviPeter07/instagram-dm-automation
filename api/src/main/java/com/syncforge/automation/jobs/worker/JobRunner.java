package com.syncforge.automation.jobs.worker;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.jobs.service.JobQueueService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/** Executa um job reivindicado e grava o resultado. */
@Component
class JobRunner {

    private static final Logger log = LoggerFactory.getLogger(JobRunner.class);
    private static final int MAX_ERROR_LENGTH = 1000;

    private final JobQueueService queue;
    private final Map<String, JobHandler> handlers;

    JobRunner(JobQueueService queue, List<JobHandler> handlers) {
        this.queue = queue;
        this.handlers = handlers.stream().collect(Collectors.toUnmodifiableMap(JobHandler::type, Function.identity()));
    }

    void run(Job job) {
        try (var jobId = MDC.putCloseable("job_id", job.id().toString());
                var tenantId = MDC.putCloseable("tenant_id", job.tenantId().value().toString())) {
            if (!execute(job)) {
                log.warn("Resultado do job {} descartado: o lease venceu e outro worker assumiu", job.type());
            }
        }
    }

    private boolean execute(Job job) {
        JobOutcome outcome;
        try {
            outcome = handle(job);
        } catch (Throwable e) {
            return fail(job, e);
        }
        return switch (outcome) {
            case JobOutcome.Done() -> queue.complete(job);
            case JobOutcome.Postpone(Instant runAt) -> queue.postpone(job, runAt);
            case JobOutcome.Dead(String reason) -> {
                log.error("Job {} encerrado sem sucesso: {}", job.type(), reason);
                yield queue.kill(job, truncate(reason));
            }
        };
    }

    private JobOutcome handle(Job job) throws Exception {
        JobHandler handler = handlers.get(job.type());
        if (handler == null) {
            throw new IllegalStateException("sem handler para " + job.type());
        }
        JobOutcome outcome = handler.handle(job);
        if (outcome == null) {
            throw new IllegalStateException("handler de %s terminou sem resultado".formatted(job.type()));
        }
        return outcome;
    }

    private boolean fail(Job job, Throwable e) {
        String error = truncate(e.getClass().getSimpleName() + ": " + e.getMessage());
        if (job.attempts() >= job.maxAttempts()) {
            log.error("Job {} desistiu após {} tentativas", job.type(), job.attempts(), e);
            return queue.kill(job, error);
        }
        log.warn("Job {} falhou na tentativa {} de {}", job.type(), job.attempts(), job.maxAttempts(), e);
        return queue.retry(job, Instant.now().plus(BackoffPolicy.delay(job.attempts())), error);
    }

    private static String truncate(String text) {
        return text == null || text.length() <= MAX_ERROR_LENGTH ? text : text.substring(0, MAX_ERROR_LENGTH);
    }
}
