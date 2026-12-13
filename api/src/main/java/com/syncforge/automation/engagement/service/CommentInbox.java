package com.syncforge.automation.engagement.service;

import com.syncforge.automation.engagement.dto.ProcessCommentPayload;
import com.syncforge.automation.jobs.JobQueue;
import com.syncforge.automation.meta.CommentListener;
import com.syncforge.automation.meta.IncomingComment;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Grava o comentário e põe na fila. O mesmo comentário duas vezes não gera segundo evento nem segundo job. */
@Component
@RequiredArgsConstructor
class CommentInbox implements CommentListener {

    private final JdbcClient jdbc;
    private final JobQueue queue;

    @Override
    public void onComment(IncomingComment comment) {
        Optional<UUID> created = jdbc.sql("""
                        insert into comment_events (tenant_id, instagram_account_id, comment_id, media_id, author_ig_id,
                                                    author_username, text, commented_at, status, reason)
                        values (:tenant, :account, :commentId, :mediaId, :authorId, :username, :text, :commentedAt,
                                :status, :reason)
                        on conflict (instagram_account_id, comment_id) do nothing
                        returning id
                        """)
                .param("tenant", comment.tenantId().value())
                .param("account", comment.accountId())
                .param("commentId", comment.commentId())
                .param("mediaId", comment.mediaId())
                .param("authorId", comment.authorId())
                .param("username", comment.authorUsername())
                .param("text", comment.text())
                .param("commentedAt", comment.commentedAt() == null ? null : Timestamp.from(comment.commentedAt()))
                .param("status", comment.fromOwnAccount() ? "IGNORED" : "RECEIVED")
                .param("reason", comment.fromOwnAccount() ? "Comentário da própria conta" : null)
                .query(UUID.class)
                .optional();
        if (created.isPresent() && !comment.fromOwnAccount()) {
            queue.enqueue(comment.tenantId(), ProcessCommentPayload.JOB_TYPE, new ProcessCommentPayload(created.get()));
        }
    }
}
