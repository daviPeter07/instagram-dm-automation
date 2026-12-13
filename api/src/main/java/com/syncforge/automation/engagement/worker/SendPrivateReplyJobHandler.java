package com.syncforge.automation.engagement.worker;

import com.syncforge.automation.engagement.dto.SendPrivateReplyPayload;
import com.syncforge.automation.engagement.usecase.SendPrivateReplyUseCase;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class SendPrivateReplyJobHandler implements JobHandler {

    private final SendPrivateReplyUseCase sendPrivateReply;
    private final JsonMapper json;

    @Override
    public String type() {
        return SendPrivateReplyPayload.JOB_TYPE;
    }

    @Override
    public JobOutcome handle(Job job) {
        SendPrivateReplyPayload payload = json.treeToValue(job.payload(), SendPrivateReplyPayload.class);
        return sendPrivateReply.execute(job.tenantId(), payload.privateReplyId(), job.attempts() >= job.maxAttempts());
    }
}
