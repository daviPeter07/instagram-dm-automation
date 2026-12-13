package com.syncforge.automation.meta.service;

import com.syncforge.automation.jobs.JobQueue;
import com.syncforge.automation.meta.dto.SyncMediaPayload;
import com.syncforge.automation.meta.entity.AccountStatus;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Coloca na fila a busca de posts, sem repetir uma que já esteja esperando a vez. */
@Service
@Transactional
public class MediaSyncRequester {

    private final InstagramAccountRepository accounts;
    private final JobQueue queue;

    MediaSyncRequester(InstagramAccountRepository accounts, JobQueue queue) {
        this.accounts = accounts;
        this.queue = queue;
    }

    public void request(InstagramAccount account) {
        if (!queue.isWaiting(account.getTenantId(), SyncMediaPayload.JOB_TYPE)) {
            queue.enqueue(account.getTenantId(), SyncMediaPayload.JOB_TYPE, new SyncMediaPayload(account.getId()));
        }
    }

    public void requestForAllAccounts() {
        accounts.findByStatusNot(AccountStatus.DISCONNECTED).forEach(this::request);
    }
}
