package com.syncforge.automation.engagement.usecase;

import com.syncforge.automation.engagement.config.EngagementProperties;
import com.syncforge.automation.engagement.service.PrivateReplyStore;
import com.syncforge.automation.engagement.service.PrivateReplyStore.Claim;
import com.syncforge.automation.jobs.JobOutcome;
import com.syncforge.automation.meta.InstagramMessenger;
import com.syncforge.automation.meta.SendResult;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Envia a DM. A reserva ({@code SENDING}) é gravada antes de chamar a Meta e o resultado depois, em outra
 * transação. Resultado ambíguo vira {@code UNKNOWN} e nunca é reenviado.
 */
@Service
@RequiredArgsConstructor
public class SendPrivateReplyUseCase {

    private final PrivateReplyStore store;
    private final InstagramMessenger messenger;
    private final EngagementProperties properties;
    private final Clock clock;

    /** @param lastAttempt esta é a última tentativa do job: um erro passageiro encerra a DM como falha */
    public JobOutcome execute(TenantId tenantId, UUID replyId, boolean lastAttempt) {
        Claim claim = store.claim(tenantId, replyId);
        return switch (claim) {
            case Claim.Finished() -> new JobOutcome.Done();
            case Claim.Wait(var until) -> new JobOutcome.Postpone(until);
            case Claim.Ready(var reply, var text) -> {
                int bytes = PrivateReplyStore.bytesOf(text);
                SendResult result = messenger.sendPrivateReply(tenantId, reply.accountId(), reply.commentId(), text);
                yield switch (result) {
                    case SendResult.Sent sent -> {
                        store.sent(tenantId, reply, bytes);
                        yield new JobOutcome.Done();
                    }
                    case SendResult.Unknown(var reason) -> {
                        store.failed(tenantId, reply, bytes, "UNKNOWN", reason);
                        yield new JobOutcome.Done();
                    }
                    case SendResult.Rejected(var reason) -> {
                        store.failed(tenantId, reply, bytes, "FAILED", reason);
                        yield new JobOutcome.Done();
                    }
                    case SendResult.AccountDisconnected(var reason) -> {
                        store.backToPending(tenantId, reply, bytes, reason);
                        yield new JobOutcome.Postpone(clock.instant().plus(properties.disconnectedRetry()));
                    }
                    case SendResult.TryAgain(var reason) -> {
                        if (lastAttempt) {
                            store.failed(tenantId, reply, bytes, "FAILED", "Acabaram as tentativas. " + reason);
                            yield new JobOutcome.Dead(reason);
                        }
                        store.backToPending(tenantId, reply, bytes, reason);
                        throw new TryAgainLaterException(reason);
                    }
                };
            }
        };
    }

    /** A DM não saiu por um motivo passageiro: o job tenta de novo com espera crescente. */
    public static class TryAgainLaterException extends RuntimeException {
        TryAgainLaterException(String reason) {
            super(reason);
        }
    }
}
