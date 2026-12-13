package com.syncforge.automation.engagement.worker;

import com.syncforge.automation.engagement.dto.SendPublicReplyPayload;
import com.syncforge.automation.engagement.usecase.SendPublicReplyUseCase;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class SendPublicReplyJobHandler implements JobHandler {

    private final SendPublicReplyUseCase sendPublicReply;
    private final JsonMapper json;

    @Override
    public String type() {
        return SendPublicReplyPayload.JOB_TYPE;
    }

    @Override
    public JobOutcome handle(Job job) {
        SendPublicReplyPayload payload = json.treeToValue(job.payload(), SendPublicReplyPayload.class);
        return sendPublicReply.execute(job.tenantId(), payload.publicReplyId(), job.attempts() >= job.maxAttempts());
    }
}
