package com.syncforge.automation.engagement.worker;

import com.syncforge.automation.engagement.service.PrivateReplyStore;
import com.syncforge.automation.engagement.service.PublicReplyStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Encerra as DMs e as respostas no comentário que ficaram presas em envio. Roda só no worker. */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true")
@RequiredArgsConstructor
class StuckSendSweeper {

    private final PrivateReplyStore store;
    private final PublicReplyStore publicReplies;

    @Scheduled(initialDelayString = "5m", fixedDelayString = "10m")
    void release() {
        int released = store.releaseStuckSends();
        if (released > 0) {
            log.warn("{} DMs presas em envio marcadas como desconhecidas", released);
        }
        int replies = publicReplies.releaseStuckSends();
        if (replies > 0) {
            log.warn("{} respostas no comentário presas em envio marcadas como desconhecidas", replies);
        }
    }
}
