package com.syncforge.automation.jobs.entity;

import com.syncforge.automation.tenancy.TenantId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "jobs")
public class JobEntity {

    private static final int DEFAULT_MAX_ATTEMPTS = 8;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(nullable = false, updatable = false)
    private String type;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private JobStatus status = JobStatus.READY;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = DEFAULT_MAX_ATTEMPTS;

    @Column(name = "run_at", nullable = false)
    private Instant runAt;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_error")
    private String lastError;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected JobEntity() {
        // JPA
    }

    public JobEntity(TenantId tenantId, String type, String payload, Instant runAt) {
        this.tenantId = tenantId.value();
        this.type = type;
        this.payload = payload;
        this.runAt = runAt;
    }

    public void start(Instant lockedUntil) {
        this.status = JobStatus.RUNNING;
        this.attempts++;
        this.lockedUntil = lockedUntil;
    }

    public void complete() {
        finish(JobStatus.DONE, null);
    }

    public void kill(String error) {
        finish(JobStatus.DEAD, error);
    }

    public void retry(Instant runAt, String error) {
        finish(JobStatus.READY, error);
        this.runAt = runAt;
    }

    /** Volta para a fila sem gastar a tentativa. */
    public void postpone(Instant runAt) {
        finish(JobStatus.READY, lastError);
        this.runAt = runAt;
        this.attempts--;
    }

    public void releaseExpiredLease() {
        finish(attempts >= maxAttempts ? JobStatus.DEAD : JobStatus.READY, "lease expirado");
    }

    private void finish(JobStatus status, String error) {
        this.status = status;
        this.lastError = error;
        this.lockedUntil = null;
    }

    public UUID getId() {
        return id;
    }

    public TenantId getTenantId() {
        return TenantId.of(tenantId);
    }

    public String getType() {
        return type;
    }

    public String getPayload() {
        return payload;
    }

    public int getAttempts() {
        return attempts;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }
}
