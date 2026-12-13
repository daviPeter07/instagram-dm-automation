package com.syncforge.automation.meta.worker;

import com.syncforge.automation.meta.service.WebhookSubscriptionRequester;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Refaz a inscrição nos avisos de comentário quando o worker sobe. Assim, depois de configurar o webhook
 * no painel da Meta, basta reiniciar o worker. Roda só no worker.
 */
@Component
@ConditionalOnProperty(name = "app.worker.enabled", havingValue = "true")
@RequiredArgsConstructor
class WebhookSubscriptionStarter {

    private final WebhookSubscriptionRequester requester;

    @EventListener(ApplicationReadyEvent.class)
    void subscribe() {
        requester.requestForAllAccounts();
    }
}
