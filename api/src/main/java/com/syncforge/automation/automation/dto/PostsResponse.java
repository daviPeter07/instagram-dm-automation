package com.syncforge.automation.automation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * @param account ausente enquanto nenhuma conta foi conectada
 * @param generalAutomations valem para todos os posts
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PostsResponse(Account account, List<Post> posts, List<AutomationSummary> generalAutomations) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Account(String username, boolean connected, String lastError, Instant lastSyncedAt) {}

    /** @param automations só as deste post; as gerais vêm à parte */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Post(
            String mediaId,
            String caption,
            String mediaType,
            String imageUrl,
            String permalink,
            Instant publishedAt,
            List<AutomationSummary> automations) {}
}
