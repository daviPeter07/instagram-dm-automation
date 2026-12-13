package com.syncforge.automation.meta.worker;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.dto.SubscribeWebhookPayload;
import com.syncforge.automation.meta.usecase.AccountUnavailableException;
import com.syncforge.automation.meta.usecase.SubscribeWebhookUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class SubscribeWebhookJobHandler implements JobHandler {

    private final SubscribeWebhookUseCase subscribe;
    private final JsonMapper json;

    @Override
    public String type() {
        return SubscribeWebhookPayload.JOB_TYPE;
    }

    @Override
    public JobOutcome handle(Job job) {
        SubscribeWebhookPayload payload = json.treeToValue(job.payload(), SubscribeWebhookPayload.class);
        try {
            subscribe.execute(job.tenantId(), payload.accountId());
            return new JobOutcome.Done();
        } catch (AccountUnavailableException e) {
            return new JobOutcome.Dead(e.getMessage());
        }
    }
}
