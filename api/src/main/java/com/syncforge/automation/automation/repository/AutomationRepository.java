package com.syncforge.automation.automation.repository;

import com.syncforge.automation.automation.entity.Automation;
import com.syncforge.automation.automation.entity.AutomationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AutomationRepository extends JpaRepository<Automation, UUID> {

    @EntityGraph(attributePaths = "keywords")
    Optional<Automation> findByIdAndTenantId(UUID id, UUID tenantId);

    @EntityGraph(attributePaths = "keywords")
    List<Automation> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    @EntityGraph(attributePaths = "keywords")
    List<Automation> findByTenantIdAndAccountIdAndStatus(UUID tenantId, UUID accountId, AutomationStatus status);
}
