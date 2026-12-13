package com.syncforge.automation.automation.service;

import com.syncforge.automation.automation.AutomationMatcher;
import com.syncforge.automation.automation.entity.Automation;
import com.syncforge.automation.automation.entity.AutomationStatus;
import com.syncforge.automation.automation.repository.AutomationRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
class AutomationMatcherService implements AutomationMatcher {

    private static final Comparator<Automation> PRIORITY = Comparator
            .comparing(Automation::appliesToAllMedia)
            .thenComparing(Automation::getCreatedAt);

    private static final String USERNAME = "{username}";

    private final AutomationRepository automations;
    private final DirectMessageComposer composer;

    @Override
    public Optional<UUID> findFor(TenantId tenantId, UUID accountId, String mediaId, String commentText) {
        return automations.findByTenantIdAndAccountIdAndStatus(tenantId.value(), accountId, AutomationStatus.ACTIVE)
                .stream()
                .filter(automation -> automation.appliesToAllMedia() || automation.appliesOnlyTo(mediaId))
                .filter(automation -> KeywordMatcher.matches(
                        automation.getMatchType(), automation.getKeywords(), commentText))
                .min(PRIORITY)
                .map(Automation::getId);
    }

    @Override
    public Optional<String> composeDirectMessage(TenantId tenantId, UUID automationId, String username) {
        return automations.findByIdAndTenantId(automationId, tenantId.value())
                .map(automation -> composer.compose(automation.getDirectMessage(), username == null ? "" : username));
    }

    @Override
    public Optional<String> composePublicReply(TenantId tenantId, UUID automationId, String username) {
        return automations.findByIdAndTenantId(automationId, tenantId.value())
                .map(Automation::getPublicReplies)
                .filter(texts -> !texts.isEmpty())
                .map(texts -> texts.get(ThreadLocalRandom.current().nextInt(texts.size()))
                        .replace(USERNAME, username == null ? "" : username));
    }
}
