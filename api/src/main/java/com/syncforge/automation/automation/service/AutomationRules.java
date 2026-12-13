package com.syncforge.automation.automation.service;

import com.syncforge.automation.automation.entity.Automation;
import com.syncforge.automation.automation.entity.AutomationStatus;
import com.syncforge.automation.automation.exception.InvalidAutomationException;
import com.syncforge.automation.automation.repository.AutomationRepository;
import com.syncforge.automation.meta.MediaCatalog;
import com.syncforge.automation.tenancy.TenantId;
import java.net.URI;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Regras que dependem de mais de um campo ou do que já está cadastrado. */
@Service
public class AutomationRules {

    private final AutomationRepository automations;
    private final MediaCatalog catalog;
    private final DirectMessageComposer composer;

    AutomationRules(AutomationRepository automations, MediaCatalog catalog, DirectMessageComposer composer) {
        this.automations = automations;
        this.catalog = catalog;
        this.composer = composer;
    }

    public void check(TenantId tenantId, Automation automation) {
        checkKeywords(automation);
        checkPosts(tenantId, automation);
        checkProductUrl(automation.getDirectMessage().productUrl());
        checkMessageSize(automation);
        checkConflicts(tenantId, automation);
    }

    /** Duas automações ativas com a mesma palavra no mesmo post: não daria para saber qual DM enviar. */
    public void checkConflicts(TenantId tenantId, Automation automation) {
        if (!automation.isActive()) {
            return;
        }
        for (Automation other : automations.findByTenantIdAndAccountIdAndStatus(
                tenantId.value(), automation.getAccountId(), AutomationStatus.ACTIVE)) {
            if (other.getId().equals(automation.getId()) || !other.sharesPostWith(automation)) {
                continue;
            }
            Set<String> repeated = new HashSet<>(automation.getKeywords());
            repeated.retainAll(other.getKeywords());
            if (!repeated.isEmpty()) {
                throw new InvalidAutomationException("keywords",
                        "“%s” já está ativa neste post, na automação “%s”"
                                .formatted(repeated.iterator().next(), other.getName()));
            }
        }
    }

    private static void checkKeywords(Automation automation) {
        if (automation.getKeywords().contains("")) {
            throw new InvalidAutomationException("keywords", "A palavra precisa ter letras, números ou emoji");
        }
    }

    private void checkPosts(TenantId tenantId, Automation automation) {
        if (automation.appliesToAllMedia()) {
            return;
        }
        if (automation.getMediaIds().isEmpty()) {
            throw new InvalidAutomationException("mediaIds", "Escolha ao menos um post");
        }
        if (!catalog.findKnownMediaIds(tenantId, automation.getMediaIds()).containsAll(automation.getMediaIds())) {
            throw new InvalidAutomationException("mediaIds", "Um dos posts não é desta conta. Atualize os posts");
        }
    }

    private static void checkProductUrl(String url) {
        if (url != null && !isHttps(url)) {
            throw new InvalidAutomationException("productUrl", "Use um link completo, começando com https://");
        }
    }

    private static boolean isHttps(String url) {
        try {
            URI uri = URI.create(url);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void checkMessageSize(Automation automation) {
        int bytes = composer.maxBytes(automation.getDirectMessage());
        if (bytes > DirectMessageComposer.MAX_BYTES) {
            throw new InvalidAutomationException("dmText",
                    "A mensagem com os links passa do limite do Instagram: %d de %d bytes"
                            .formatted(bytes, DirectMessageComposer.MAX_BYTES));
        }
    }
}
