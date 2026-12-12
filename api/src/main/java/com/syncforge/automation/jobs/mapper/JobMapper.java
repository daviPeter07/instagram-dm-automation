package com.syncforge.automation.jobs.mapper;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.entity.JobEntity;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Instant;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Converte entre a entidade e o {@link Job} visto pelos outros módulos; o payload vira JSON no banco. */
@Component
public class JobMapper {

    private final JsonMapper json;

    JobMapper(JsonMapper json) {
        this.json = json;
    }

    public JobEntity toEntity(TenantId tenantId, String type, Object payload, Instant runAt) {
        return new JobEntity(tenantId, type, json.writeValueAsString(payload), runAt);
    }

    public Job toJob(JobEntity entity) {
        return new Job(
                entity.getId(),
                entity.getTenantId(),
                entity.getType(),
                json.readTree(entity.getPayload()),
                entity.getAttempts(),
                entity.getMaxAttempts());
    }
}
