package com.syncforge.automation.jobs.repository;

import com.syncforge.automation.jobs.entity.JobEntity;
import com.syncforge.automation.jobs.entity.JobStatus;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.QueryHints;

public interface JobRepository extends JpaRepository<JobEntity, UUID> {

    String LOCK_TIMEOUT = "jakarta.persistence.lock.timeout";

    /** Valor que o Hibernate traduz para {@code FOR UPDATE SKIP LOCKED}. */
    String SKIP_LOCKED = "-2";

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = LOCK_TIMEOUT, value = SKIP_LOCKED))
    List<JobEntity> findByStatusAndRunAtLessThanEqualOrderByRunAt(JobStatus status, Instant now, Limit limit);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = LOCK_TIMEOUT, value = SKIP_LOCKED))
    List<JobEntity> findByStatusAndLockedUntilBefore(JobStatus status, Instant now);

    boolean existsByTenantIdAndTypeAndStatusAndRunAtLessThanEqual(
            UUID tenantId, String type, JobStatus status, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<JobEntity> findByIdAndStatusAndAttempts(UUID id, JobStatus status, int attempts);
}
