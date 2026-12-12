package com.syncforge.automation.jobs.worker;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.syncforge.automation.jobs.service.JobQueueService;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class PollingLoopTests {

    private final JobQueueService queue = mock();
    private final WorkerProperties properties =
            new WorkerProperties(true, Duration.ofMillis(10), 1, Duration.ofMinutes(5), Duration.ofSeconds(30));

    @Test
    void keepsPollingAfterAnError() {
        when(queue.claim(anyInt(), any())).thenThrow(new NoClassDefFoundError("falha grave")).thenReturn(List.of());

        try (var loop = new PollingLoop(queue, mock(), properties)) {
            loop.start();

            verify(queue, timeout(2000).atLeast(3)).claim(anyInt(), any());
        }
    }
}
