package com.syncforge.automation.meta.repository;

import com.syncforge.automation.meta.entity.AccountStatus;
import com.syncforge.automation.meta.entity.InstagramAccount;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface InstagramAccountRepository extends JpaRepository<InstagramAccount, UUID> {

    Optional<InstagramAccount> findByIgUserId(String igUserId);

    Optional<InstagramAccount> findByIdAndTenantId(UUID id, UUID tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<InstagramAccount> findLockedByIdAndTenantId(UUID id, UUID tenantId);

    /** Nesta fase cada tenant usa uma conta só: a primeira conectada. */
    Optional<InstagramAccount> findFirstByTenantIdOrderByCreatedAt(UUID tenantId);

    List<InstagramAccount> findByStatusNot(AccountStatus status);
}
