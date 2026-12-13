package com.syncforge.automation.jobs.worker;

import com.syncforge.automation.jobs.service.JobQueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/** Liga e desliga o consumo da fila junto com a aplicação. Só existe com {@code app.worker.enabled=true}. */
@Component
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true")
@Slf4j
@RequiredArgsConstructor
class JobWorker implements SmartLifecycle {

    private final JobQueueService queue;
    private final JobRunner runner;
    private final WorkerProperties properties;

    private volatile PollingLoop loop;

    @Override
    public synchronized void start() {
        if (loop == null) {
            loop = new PollingLoop(queue, runner, properties);
            loop.start();
            log.info("Worker iniciado: até {} jobs ao mesmo tempo", properties.concurrency());
        }
    }

    @Override
    public synchronized void stop() {
        if (loop != null) {
            loop.close();
            loop = null;
            log.info("Worker parado");
        }
    }

    @Override
    public boolean isRunning() {
        return loop != null;
    }
}
