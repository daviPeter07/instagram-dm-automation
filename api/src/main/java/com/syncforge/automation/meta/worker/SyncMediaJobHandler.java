package com.syncforge.automation.meta.worker;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.dto.SyncMediaPayload;
import com.syncforge.automation.meta.usecase.AccountUnavailableException;
import com.syncforge.automation.meta.usecase.SyncMediaUseCase;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class SyncMediaJobHandler implements JobHandler {

    private final SyncMediaUseCase syncMedia;
    private final JsonMapper json;

    SyncMediaJobHandler(SyncMediaUseCase syncMedia, JsonMapper json) {
        this.syncMedia = syncMedia;
        this.json = json;
    }

    @Override
    public String type() {
        return SyncMediaPayload.JOB_TYPE;
    }

    @Override
    public JobOutcome handle(Job job) {
        SyncMediaPayload payload = json.treeToValue(job.payload(), SyncMediaPayload.class);
        try {
            syncMedia.execute(job.tenantId(), payload.accountId());
            return new JobOutcome.Done();
        } catch (AccountUnavailableException e) {
            return new JobOutcome.Dead(e.getMessage());
        }
    }
}
