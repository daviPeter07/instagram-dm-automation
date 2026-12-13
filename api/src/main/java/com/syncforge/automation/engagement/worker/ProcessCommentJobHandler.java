package com.syncforge.automation.engagement.worker;

import com.syncforge.automation.engagement.dto.ProcessCommentPayload;
import com.syncforge.automation.engagement.usecase.ProcessCommentUseCase;
import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class ProcessCommentJobHandler implements JobHandler {

    private final ProcessCommentUseCase processComment;
    private final JsonMapper json;

    @Override
    public String type() {
        return ProcessCommentPayload.JOB_TYPE;
    }

    @Override
    public JobOutcome handle(Job job) {
        ProcessCommentPayload payload = json.treeToValue(job.payload(), ProcessCommentPayload.class);
        processComment.execute(job.tenantId(), payload.commentEventId());
        return new JobOutcome.Done();
    }
}
