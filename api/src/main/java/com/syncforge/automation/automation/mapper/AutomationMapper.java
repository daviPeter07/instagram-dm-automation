package com.syncforge.automation.automation.mapper;

import com.syncforge.automation.automation.dto.AutomationRequest;
import com.syncforge.automation.automation.dto.AutomationResponse;
import com.syncforge.automation.automation.dto.AutomationSummary;
import com.syncforge.automation.automation.dto.DmPreviewRequest;
import com.syncforge.automation.automation.dto.PostsResponse;
import com.syncforge.automation.automation.entity.Automation;
import com.syncforge.automation.automation.entity.AutomationTarget;
import com.syncforge.automation.automation.entity.DirectMessage;
import com.syncforge.automation.automation.service.KeywordNormalizer;
import com.syncforge.automation.meta.ConnectedAccount;
import com.syncforge.automation.meta.InstagramPost;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AutomationMapper {

    public void copy(AutomationRequest request, Automation automation) {
        automation.rename(request.name().strip());
        automation.setActive(request.active());
        automation.matchOn(
                request.matchType(),
                request.keywords().stream().map(KeywordNormalizer::normalize).toList());
        if (request.target() == AutomationTarget.ALL_MEDIA) {
            automation.targetAllMedia();
        } else {
            automation.targetMedia(
                    request.mediaIds() == null ? List.of() : new LinkedHashSet<>(request.mediaIds()));
        }
        automation.answerWith(
                request.publicReplies() == null
                        ? List.of()
                        : request.publicReplies().stream().map(String::strip).toList(),
                new DirectMessage(
                        request.dmText().strip(),
                        emptyToNull(request.productUrl()),
                        emptyToNull(request.utmSource()),
                        emptyToNull(request.utmMedium()),
                        emptyToNull(request.utmCampaign()),
                        emptyToNull(request.whatsappNumber()),
                        emptyToNull(request.whatsappMessage())));
    }

    public DirectMessage toDirectMessage(DmPreviewRequest request) {
        return new DirectMessage(
                request.dmText(),
                emptyToNull(request.productUrl()),
                request.utmSource(),
                request.utmMedium(),
                request.utmCampaign(),
                emptyToNull(request.whatsappNumber()),
                request.whatsappMessage());
    }

    public AutomationResponse toResponse(Automation automation) {
        DirectMessage message = automation.getDirectMessage();
        return new AutomationResponse(
                automation.getId(),
                automation.getName(),
                automation.isActive(),
                automation.getMatchType(),
                automation.getTarget(),
                automation.getMediaIds(),
                automation.getKeywords(),
                automation.getPublicReplies(),
                message.text(),
                message.productUrl(),
                message.utmSource(),
                message.utmMedium(),
                message.utmCampaign(),
                message.whatsappNumber(),
                message.whatsappMessage());
    }

    public AutomationSummary toSummary(Automation automation) {
        return new AutomationSummary(
                automation.getId(), automation.getName(), automation.isActive(), automation.getKeywords());
    }

    public PostsResponse.Account toAccount(ConnectedAccount account) {
        return new PostsResponse.Account(
                account.username(), account.connected(), account.lastError(), account.lastSyncedAt());
    }

    public PostsResponse.Post toPost(InstagramPost post, List<AutomationSummary> automations) {
        return new PostsResponse.Post(
                post.mediaId(),
                post.caption(),
                post.mediaType(),
                post.imageUrl(),
                post.permalink(),
                post.publishedAt(),
                automations);
    }

    private static String emptyToNull(String value) {
        return StringUtils.hasText(value) ? value.strip() : null;
    }
}
