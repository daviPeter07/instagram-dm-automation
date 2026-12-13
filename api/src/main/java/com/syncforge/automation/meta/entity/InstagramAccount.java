package com.syncforge.automation.meta.entity;

import com.syncforge.automation.tenancy.TenantId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "instagram_accounts")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InstagramAccount {

    /** Validade do token gerado no painel da Meta (o do {@code .env}). O do login não vence. */
    public static final Duration TOKEN_LIFETIME = Duration.ofDays(60);

    @Getter
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Getter
    @Column(name = "ig_user_id", nullable = false, unique = true, updatable = false)
    private String igUserId;

    @Getter
    @Column(nullable = false)
    private String username;

    @Getter
    @Column(name = "access_token_encrypted", nullable = false)
    private byte[] accessTokenEncrypted;

    @Column(name = "token_issued_at", nullable = false)
    private Instant tokenIssuedAt;

    /** Nulo: o token não vence. */
    @Column(name = "token_expires_at")
    private Instant tokenExpiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status;

    @Getter
    @Column(name = "last_error")
    private String lastError;

    @Getter
    @Column(name = "media_synced_at")
    private Instant mediaSyncedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public InstagramAccount(TenantId tenantId, String igUserId) {
        this.tenantId = tenantId.value();
        this.igUserId = igUserId;
    }

    /** @param tokenExpiresAt nulo quando o token não vence */
    public void connect(String username, byte[] accessTokenEncrypted, Instant tokenIssuedAt, Instant tokenExpiresAt) {
        this.username = username;
        this.accessTokenEncrypted = accessTokenEncrypted;
        this.tokenIssuedAt = tokenIssuedAt;
        this.tokenExpiresAt = tokenExpiresAt;
        this.status = AccountStatus.ACTIVE;
        this.lastError = null;
    }

    public void disconnect(String reason) {
        this.status = AccountStatus.DISCONNECTED;
        this.lastError = reason;
    }

    public void markMediaSynced(Instant startedAt) {
        this.mediaSyncedAt = startedAt;
    }

    public boolean hasMediaSyncedAfter(Instant instant) {
        return mediaSyncedAt != null && mediaSyncedAt.isAfter(instant);
    }

    public boolean isConnected() {
        return status != AccountStatus.DISCONNECTED;
    }

    public boolean usesToken(byte[] encrypted) {
        return Arrays.equals(accessTokenEncrypted, encrypted);
    }

    public boolean belongsTo(TenantId tenant) {
        return tenantId.equals(tenant.value());
    }

    public boolean hasTokenIssuedAfter(Instant instant) {
        return tokenIssuedAt != null && tokenIssuedAt.isAfter(instant);
    }

    public boolean hasTokenIssuedAt(Instant instant) {
        return instant.equals(tokenIssuedAt);
    }

    public TenantId getTenantId() {
        return TenantId.of(tenantId);
    }
}
