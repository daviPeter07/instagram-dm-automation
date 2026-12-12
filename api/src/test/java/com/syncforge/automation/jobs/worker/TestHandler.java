package com.syncforge.automation.jobs.worker;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobHandler;
import com.syncforge.automation.jobs.JobOutcome;

record TestHandler(String type, Body body) implements JobHandler {

    interface Body {
        JobOutcome apply(Job job) throws Exception;
    }

    @Override
    public JobOutcome handle(Job job) throws Exception {
        return body.apply(job);
    }
}
