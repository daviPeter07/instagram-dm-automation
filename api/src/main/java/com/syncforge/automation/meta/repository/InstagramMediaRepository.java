package com.syncforge.automation.meta.repository;

import com.syncforge.automation.meta.entity.InstagramMedia;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstagramMediaRepository extends JpaRepository<InstagramMedia, UUID> {

    List<InstagramMedia> findByTenantIdAndAccountId(UUID tenantId, UUID accountId);

    List<InstagramMedia> findByTenantIdAndRemovedAtIsNullOrderByPublishedAtDesc(UUID tenantId);

    List<InstagramMedia> findByTenantIdAndMediaIdIn(UUID tenantId, Collection<String> mediaIds);
}
