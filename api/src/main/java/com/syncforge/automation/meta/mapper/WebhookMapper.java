package com.syncforge.automation.meta.mapper;

import com.syncforge.automation.meta.dto.WebhookNotification;
import com.syncforge.automation.meta.dto.WebhookNotification.Change;
import com.syncforge.automation.meta.dto.WebhookNotification.Entry;
import com.syncforge.automation.meta.dto.WebhookNotification.Value;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

/** Tira do aviso da Meta os comentários que dá para atender. Os incompletos ficam de fora. */
@Slf4j
public final class WebhookMapper {

    private static final String COMMENTS = "comments";
    /** Abaixo disso o horário veio em segundos; acima, em milissegundos. */
    private static final long SECONDS_LIMIT = 100_000_000_000L;

    /** Comentário como veio, antes de saber de qual tenant é. */
    public record ReceivedComment(
            String igUserId, String commentId, String mediaId, String authorId, String authorUsername,
            String text, Instant sentAt) {}

    private WebhookMapper() {}

    public static List<ReceivedComment> comments(WebhookNotification notification) {
        List<ReceivedComment> comments = new ArrayList<>();
        if (notification.entry() == null) {
            return comments;
        }
        for (Entry entry : notification.entry()) {
            if (entry == null || entry.changes() == null) {
                continue;
            }
            for (Change change : entry.changes()) {
                if (change != null && COMMENTS.equals(change.field())) {
                    toComment(entry, change.value()).ifPresent(comments::add);
                }
            }
        }
        return comments;
    }

    private static Optional<ReceivedComment> toComment(Entry entry, Value value) {
        if (value == null
                || !StringUtils.hasText(entry.id())
                || !StringUtils.hasText(value.anyCommentId())
                || value.media() == null || !StringUtils.hasText(value.media().id())
                || value.from() == null || !StringUtils.hasText(value.from().id())
                || !StringUtils.hasText(value.text())) {
            log.warn("Comentário incompleto no webhook ignorado (comentário {})",
                    value == null ? null : value.anyCommentId());
            return Optional.empty();
        }
        return Optional.of(new ReceivedComment(
                entry.id(), value.anyCommentId(), value.media().id(), value.from().id(), value.from().username(),
                value.text(), toInstant(entry.time())));
    }

    private static Instant toInstant(Long time) {
        if (time == null || time <= 0) {
            return null;
        }
        return time < SECONDS_LIMIT ? Instant.ofEpochSecond(time) : Instant.ofEpochMilli(time);
    }
}
