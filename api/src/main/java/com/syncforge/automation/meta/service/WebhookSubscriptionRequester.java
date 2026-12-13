package com.syncforge.automation.meta.service;

import com.syncforge.automation.jobs.JobQueue;
import com.syncforge.automation.meta.dto.SubscribeWebhookPayload;
import com.syncforge.automation.meta.entity.AccountStatus;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Coloca na fila a inscrição da conta nos avisos de comentário, sem repetir uma que já esteja esperando. */
@Service
@Transactional
@RequiredArgsConstructor
public class WebhookSubscriptionRequester {

    private final InstagramAccountRepository accounts;
    private final JobQueue queue;

    public void request(InstagramAccount account) {
        if (!queue.isWaiting(account.getTenantId(), SubscribeWebhookPayload.JOB_TYPE)) {
            queue.enqueue(account.getTenantId(), SubscribeWebhookPayload.JOB_TYPE,
                    new SubscribeWebhookPayload(account.getId()));
        }
    }

    public void requestForAllAccounts() {
        accounts.findByStatusNot(AccountStatus.DISCONNECTED).forEach(this::request);
    }
}
