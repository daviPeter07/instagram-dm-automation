package com.syncforge.automation.automation.usecase;

import com.syncforge.automation.automation.dto.AutomationSummary;
import com.syncforge.automation.automation.dto.PostsResponse;
import com.syncforge.automation.automation.entity.Automation;
import com.syncforge.automation.automation.mapper.AutomationMapper;
import com.syncforge.automation.automation.repository.AutomationRepository;
import com.syncforge.automation.meta.MediaCatalog;
import com.syncforge.automation.tenancy.TenantId;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Posts da conta com as automações de cada um. */
@Service
public class ListPostsUseCase {

    private final MediaCatalog catalog;
    private final AutomationRepository automations;
    private final AutomationMapper mapper;

    ListPostsUseCase(MediaCatalog catalog, AutomationRepository automations, AutomationMapper mapper) {
        this.catalog = catalog;
        this.automations = automations;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PostsResponse execute(TenantId tenantId) {
        List<Automation> all = automations.findByTenantIdOrderByCreatedAtDesc(tenantId.value());
        return new PostsResponse(
                catalog.findAccount(tenantId).map(mapper::toAccount).orElse(null),
                catalog.findPosts(tenantId).stream()
                        .map(post -> mapper.toPost(
                                post, summaries(all, automation -> automation.appliesOnlyTo(post.mediaId()))))
                        .toList(),
                summaries(all, Automation::appliesToAllMedia));
    }

    private List<AutomationSummary> summaries(List<Automation> all, Predicate<Automation> filter) {
        return all.stream().filter(filter).map(mapper::toSummary).toList();
    }
}
