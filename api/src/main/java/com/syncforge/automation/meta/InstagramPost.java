package com.syncforge.automation.meta;

import java.time.Instant;

/** @param imageUrl miniatura do vídeo ou a própria imagem; pode ser nula */
public record InstagramPost(
        String mediaId, String caption, String mediaType, String imageUrl, String permalink, Instant publishedAt) {}
