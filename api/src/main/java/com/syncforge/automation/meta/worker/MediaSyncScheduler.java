package com.syncforge.automation.meta.worker;

import com.syncforge.automation.meta.service.MediaSyncRequester;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Busca posts novos de tempos em tempos. Roda só no worker. */
@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true")
@RequiredArgsConstructor
class MediaSyncScheduler {

    private final MediaSyncRequester syncRequester;

    @Scheduled(initialDelayString = "1m", fixedDelayString = "${app.meta.media-sync-interval:1h}")
    void requestSync() {
        syncRequester.requestForAllAccounts();
    }
}
