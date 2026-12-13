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

@Entity
@Table(name = "instagram_media")
public class InstagramMedia {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    @Column(name = "instagram_account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "media_id", nullable = false, updatable = false)
    private String mediaId;

    private String caption;

    @Column(name = "media_type", nullable = false)
    private String mediaType;

    @Column(name = "media_url")
    private String mediaUrl;

    @Column(name = "thumbnail_url")
    private String thumbnailUrl;

    @Column(nullable = false)
    private String permalink;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;

    @Column(name = "removed_at")
    private Instant removedAt;

    protected InstagramMedia() {
        // JPA
    }

    public InstagramMedia(TenantId tenantId, UUID accountId, String mediaId) {
        this.tenantId = tenantId.value();
        this.accountId = accountId;
        this.mediaId = mediaId;
    }

    public void describe(String caption, String mediaType, String permalink, Instant publishedAt) {
        this.caption = caption;
        this.mediaType = mediaType;
        this.permalink = permalink;
        this.publishedAt = publishedAt;
    }

    public void changeImages(String mediaUrl, String thumbnailUrl) {
        this.mediaUrl = mediaUrl;
        this.thumbnailUrl = thumbnailUrl;
    }

    public void markSeen(Instant now) {
        this.syncedAt = now;
        this.removedAt = null;
    }

    public void markRemoved(Instant now) {
        if (removedAt == null) {
            removedAt = now;
        }
    }

    /** Vídeo sem miniatura fica sem imagem: {@code mediaUrl} dele é o arquivo do vídeo. */
    public String getImageUrl() {
        if (thumbnailUrl != null) {
            return thumbnailUrl;
        }
        return "VIDEO".equals(mediaType) ? null : mediaUrl;
    }

    public String getMediaId() {
        return mediaId;
    }

    public String getCaption() {
        return caption;
    }

    public String getMediaType() {
        return mediaType;
    }

    public String getPermalink() {
        return permalink;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
