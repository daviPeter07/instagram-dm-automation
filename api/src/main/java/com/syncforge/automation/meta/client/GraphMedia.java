package com.syncforge.automation.meta.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/** Um post como a Graph API devolve. Legenda e imagens podem não vir. */
public record GraphMedia(
        String id,
        String caption,
        @JsonProperty("media_type") String mediaType,
        @JsonProperty("media_url") String mediaUrl,
        @JsonProperty("thumbnail_url") String thumbnailUrl,
        String permalink,
        Instant timestamp) {}
