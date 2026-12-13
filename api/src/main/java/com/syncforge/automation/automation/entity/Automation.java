package com.syncforge.automation.automation.entity;

import com.syncforge.automation.tenancy.TenantId;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "automations")
public class Automation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "instagram_account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AutomationStatus status = AutomationStatus.PAUSED;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_type", nullable = false)
    private MatchType matchType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AutomationTarget target;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "target_media_ids", nullable = false, columnDefinition = "text[]")
    private List<String> mediaIds = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "automation_keywords", joinColumns = @JoinColumn(name = "automation_id"))
    private Set<AutomationKeyword> keywords = new HashSet<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "public_reply_texts", nullable = false, columnDefinition = "text[]")
    private List<String> publicReplies = new ArrayList<>();

    @Embedded
    private DirectMessage directMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Automation() {
        // JPA
    }

    public Automation(TenantId tenantId, UUID accountId) {
        this.tenantId = tenantId.value();
        this.accountId = accountId;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void answerWith(List<String> publicReplies, DirectMessage directMessage) {
        this.publicReplies = new ArrayList<>(publicReplies);
        this.directMessage = directMessage;
    }

    public void matchOn(MatchType matchType, Collection<String> normalizedKeywords) {
        this.matchType = matchType;
        Set<AutomationKeyword> wanted = new HashSet<>();
        normalizedKeywords.forEach(keyword -> wanted.add(new AutomationKeyword(tenantId, keyword)));
        keywords.retainAll(wanted);
        keywords.addAll(wanted);
    }

    public void targetAllMedia() {
        this.target = AutomationTarget.ALL_MEDIA;
        this.mediaIds = new ArrayList<>();
    }

    public void targetMedia(Collection<String> mediaIds) {
        this.target = AutomationTarget.SPECIFIC_MEDIA;
        this.mediaIds = new ArrayList<>(mediaIds);
    }

    public void setActive(boolean active) {
        this.status = active ? AutomationStatus.ACTIVE : AutomationStatus.PAUSED;
    }

    /** Uma automação geral não disputa com a de um post específico: a específica sempre vence. */
    public boolean sharesPostWith(Automation other) {
        if (target != other.target) {
            return false;
        }
        return target == AutomationTarget.ALL_MEDIA || mediaIds.stream().anyMatch(other.mediaIds::contains);
    }

    public boolean appliesOnlyTo(String mediaId) {
        return target == AutomationTarget.SPECIFIC_MEDIA && mediaIds.contains(mediaId);
    }

    public boolean appliesToAllMedia() {
        return target == AutomationTarget.ALL_MEDIA;
    }

    public boolean isActive() {
        return status == AutomationStatus.ACTIVE;
    }

    /** Em ordem alfabética. */
    public Set<String> getKeywords() {
        Set<String> sorted = new TreeSet<>();
        keywords.forEach(keyword -> sorted.add(keyword.keyword()));
        return sorted;
    }

    public UUID getId() {
        return id;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public String getName() {
        return name;
    }

    public MatchType getMatchType() {
        return matchType;
    }

    public AutomationTarget getTarget() {
        return target;
    }

    public List<String> getMediaIds() {
        return List.copyOf(mediaIds);
    }

    public List<String> getPublicReplies() {
        return List.copyOf(publicReplies);
    }

    public DirectMessage getDirectMessage() {
        return directMessage;
    }
}
