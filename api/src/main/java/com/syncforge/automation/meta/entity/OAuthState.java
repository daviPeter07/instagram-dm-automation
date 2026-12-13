package com.syncforge.automation.meta.entity;

import com.syncforge.automation.tenancy.TenantId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

/** Uma ida à tela de login da Meta. Vale uma vez só e por pouco tempo. */
@Entity
@Table(name = "oauth_states")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OAuthState {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "state_hash", nullable = false, unique = true, updatable = false)
    private byte[] stateHash;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public OAuthState(TenantId tenantId, byte[] stateHash, Instant expiresAt) {
        this.tenantId = tenantId.value();
        this.stateHash = stateHash;
        this.expiresAt = expiresAt;
    }

    public boolean isValidAt(Instant instant) {
        return expiresAt.isAfter(instant);
    }

    public TenantId getTenantId() {
        return TenantId.of(tenantId);
    }
}
