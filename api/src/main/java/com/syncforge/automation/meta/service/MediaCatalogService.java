package com.syncforge.automation.meta.service;

import com.syncforge.automation.meta.ConnectedAccount;
import com.syncforge.automation.meta.InstagramPost;
import com.syncforge.automation.meta.MediaCatalog;
import com.syncforge.automation.meta.client.FetchedMedia;
import com.syncforge.automation.meta.client.GraphMedia;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.entity.InstagramMedia;
import com.syncforge.automation.meta.mapper.MediaMapper;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import com.syncforge.automation.meta.repository.InstagramMediaRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MediaCatalogService implements MediaCatalog {

    private final InstagramAccountRepository accounts;
    private final InstagramMediaRepository media;
    private final MediaMapper mapper;
    private final MediaSyncRequester syncRequester;

    MediaCatalogService(
            InstagramAccountRepository accounts,
            InstagramMediaRepository media,
            MediaMapper mapper,
            MediaSyncRequester syncRequester) {
        this.accounts = accounts;
        this.media = media;
        this.mapper = mapper;
        this.syncRequester = syncRequester;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConnectedAccount> findAccount(TenantId tenantId) {
        return accounts.findFirstByTenantIdOrderByCreatedAt(tenantId.value()).map(mapper::toConnectedAccount);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InstagramPost> findPosts(TenantId tenantId) {
        return media.findByTenantIdAndRemovedAtIsNullOrderByPublishedAtDesc(tenantId.value()).stream()
                .map(mapper::toPost)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> findKnownMediaIds(TenantId tenantId, Collection<String> mediaIds) {
        return media.findByTenantIdAndMediaIdIn(tenantId.value(), mediaIds).stream()
                .map(InstagramMedia::getMediaId)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void requestSync(TenantId tenantId) {
        accounts.findFirstByTenantIdOrderByCreatedAt(tenantId.value())
                .filter(InstagramAccount::isConnected)
                .ifPresent(syncRequester::request);
    }

    /**
     * Grava o resultado de uma busca. Só uma busca completa permite dizer que um post foi apagado.
     *
     * <p>Se outra busca começou depois e já gravou, este resultado está velho e é descartado.
     */
    public void store(TenantId tenantId, UUID accountId, FetchedMedia fetched, Instant startedAt) {
        InstagramAccount account =
                accounts.findLockedByIdAndTenantId(accountId, tenantId.value()).orElseThrow();
        if (account.hasMediaSyncedAfter(startedAt)) {
            return;
        }
        Map<String, InstagramMedia> stored = media.findByTenantIdAndAccountId(tenantId.value(), accountId).stream()
                .collect(Collectors.toMap(InstagramMedia::getMediaId, Function.identity()));

        for (GraphMedia item : fetched.items()) {
            InstagramMedia entity = stored.remove(item.id());
            if (entity == null) {
                entity = new InstagramMedia(tenantId, accountId, item.id());
            }
            mapper.copy(item, entity);
            entity.markSeen(startedAt);
            media.save(entity);
        }
        if (fetched.complete()) {
            stored.values().forEach(missing -> missing.markRemoved(startedAt));
        }
        account.markMediaSynced(startedAt);
    }
}
