package com.syncforge.automation.jobs.service;

import com.syncforge.automation.jobs.Job;
import com.syncforge.automation.jobs.JobQueue;
import com.syncforge.automation.jobs.entity.JobEntity;
import com.syncforge.automation.jobs.entity.JobStatus;
import com.syncforge.automation.jobs.mapper.JobMapper;
import com.syncforge.automation.jobs.repository.JobRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fila na tabela {@code jobs}.
 *
 * <p>Quem encerra um job precisa ainda ser o dono dele: a busca por {@code attempts} descarta o
 * resultado atrasado de um worker que perdeu o lease. Nesse caso os métodos devolvem {@code false}.
 */
@Service
@Transactional
public class JobQueueService implements JobQueue {

    private final JobRepository jobs;
    private final JobMapper mapper;

    JobQueueService(JobRepository jobs, JobMapper mapper) {
        this.jobs = jobs;
        this.mapper = mapper;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID enqueue(TenantId tenantId, String type, Object payload) {
        return enqueue(tenantId, type, payload, Instant.now());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID enqueue(TenantId tenantId, String type, Object payload, Instant runAt) {
        return jobs.save(mapper.toEntity(tenantId, type, payload, runAt)).getId();
    }

    @Override
    public boolean isWaiting(TenantId tenantId, String type) {
        return jobs.existsByTenantIdAndTypeAndStatusAndRunAtLessThanEqual(
                tenantId.value(), type, JobStatus.READY, Instant.now());
    }

    public List<Job> claim(int limit, Duration lease) {
        Instant now = Instant.now();
        List<JobEntity> ready =
                jobs.findByStatusAndRunAtLessThanEqualOrderByRunAt(JobStatus.READY, now, Limit.of(limit));
        ready.forEach(job -> job.start(now.plus(lease)));
        return ready.stream().map(mapper::toJob).toList();
    }

    public boolean complete(Job job) {
        return updateIfOwned(job, JobEntity::complete);
    }

    public boolean retry(Job job, Instant runAt, String error) {
        return updateIfOwned(job, entity -> entity.retry(runAt, error));
    }

    public boolean postpone(Job job, Instant runAt) {
        return updateIfOwned(job, entity -> entity.postpone(runAt));
    }

    public boolean kill(Job job, String error) {
        return updateIfOwned(job, entity -> entity.kill(error));
    }

    /** Devolve à fila os jobs cujo worker morreu ou estourou o tempo. */
    public int releaseExpired() {
        List<JobEntity> expired = jobs.findByStatusAndLockedUntilBefore(JobStatus.RUNNING, Instant.now());
        expired.forEach(JobEntity::releaseExpiredLease);
        return expired.size();
    }

    private boolean updateIfOwned(Job job, Consumer<JobEntity> change) {
        var owned = jobs.findByIdAndStatusAndAttempts(job.id(), JobStatus.RUNNING, job.attempts());
        owned.ifPresent(change);
        return owned.isPresent();
    }
}
