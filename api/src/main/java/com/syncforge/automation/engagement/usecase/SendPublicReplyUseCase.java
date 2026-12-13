package com.syncforge.automation.engagement.usecase;

import com.syncforge.automation.engagement.config.EngagementProperties;
import com.syncforge.automation.engagement.service.PublicReplyStore;
import com.syncforge.automation.engagement.service.PublicReplyStore.Claim;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.InstagramMessenger;
import com.syncforge.automation.meta.SendResult;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Responde o comentário depois da DM. Mesmas regras da DM: resultado ambíguo vira {@code UNKNOWN} e não repete. */
@Service
@RequiredArgsConstructor
public class SendPublicReplyUseCase {

    private final PublicReplyStore store;
    private final InstagramMessenger messenger;
    private final EngagementProperties properties;
    private final Clock clock;

    /** @param lastAttempt esta é a última tentativa do job: um erro passageiro encerra a resposta como falha */
    public JobOutcome execute(TenantId tenantId, UUID replyId, boolean lastAttempt) {
        Claim claim = store.claim(tenantId, replyId);
        return switch (claim) {
            case Claim.Finished() -> new JobOutcome.Done();
            case Claim.Wait(var until) -> new JobOutcome.Postpone(until);
            case Claim.Ready(var reply) -> {
                SendResult result = messenger.replyToComment(tenantId, reply.accountId(), reply.commentId(), reply.text());
                yield switch (result) {
                    case SendResult.Sent(var replyCommentId) -> {
                        store.sent(tenantId, reply, replyCommentId);
                        yield new JobOutcome.Done();
                    }
                    case SendResult.Unknown(var reason) -> {
                        store.failed(tenantId, reply, "UNKNOWN", reason);
                        yield new JobOutcome.Done();
                    }
                    case SendResult.Rejected(var reason) -> {
                        store.failed(tenantId, reply, "FAILED", reason);
                        yield new JobOutcome.Done();
                    }
                    case SendResult.AccountDisconnected(var reason) -> {
                        store.backToPending(tenantId, reply, reason);
                        yield new JobOutcome.Postpone(clock.instant().plus(properties.disconnectedRetry()));
                    }
                    case SendResult.TryAgain(var reason) -> {
                        if (lastAttempt) {
                            store.failed(tenantId, reply, "FAILED", "Acabaram as tentativas. " + reason);
                            yield new JobOutcome.Dead(reason);
                        }
                        store.backToPending(tenantId, reply, reason);
                        throw new SendPrivateReplyUseCase.TryAgainLaterException(reason);
                    }
                };
            }
        };
    }
}
