package com.syncforge.automation.meta.usecase;

import com.syncforge.automation.meta.dto.ConnectAccountCommand;
import com.syncforge.automation.meta.dto.ConnectAccountResult;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import com.syncforge.automation.meta.service.MediaSyncRequester;
import com.syncforge.automation.meta.service.WebhookSubscriptionRequester;
import com.syncforge.automation.meta.service.TokenCipher;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria a conta ou troca o token dela. Um token mais antigo que o gravado é ignorado. Ao conectar, busca os
 * posts e inscreve a conta nos avisos de comentário.
 */
@Service
@RequiredArgsConstructor
public class ConnectInstagramAccountUseCase {

    private final InstagramAccountRepository accounts;
    private final TokenCipher cipher;
    private final MediaSyncRequester syncRequester;
    private final WebhookSubscriptionRequester subscriptionRequester;

    @Transactional
    public ConnectAccountResult execute(ConnectAccountCommand command) {
        InstagramAccount account = accounts.findByIgUserId(command.igUserId())
                .orElseGet(() -> new InstagramAccount(command.tenantId(), command.igUserId()));

        if (!account.belongsTo(command.tenantId())) {
            return ConnectAccountResult.OWNED_BY_ANOTHER_TENANT;
        }
        if (keepsStoredToken(account, command)) {
            return ConnectAccountResult.UNCHANGED;
        }
        requireValid(command);

        account.connect(command.username(), cipher.encrypt(command.accessToken()), command.tokenIssuedAt(),
                command.tokenExpiresAt());
        InstagramAccount saved = accounts.save(account);
        syncRequester.request(saved);
        subscriptionRequester.request(saved);
        return ConnectAccountResult.CONNECTED;
    }

    private boolean keepsStoredToken(InstagramAccount account, ConnectAccountCommand command) {
        if (account.hasTokenIssuedAfter(command.tokenIssuedAt())) {
            // Se a chave mudou, é melhor falhar agora do que na primeira DM.
            cipher.decrypt(account.getAccessTokenEncrypted());
            return true;
        }
        return account.hasTokenIssuedAt(command.tokenIssuedAt())
                && cipher.matches(command.accessToken(), account.getAccessTokenEncrypted());
    }

    private static void requireValid(ConnectAccountCommand command) {
        Instant now = Instant.now();
        Instant issuedAt = command.tokenIssuedAt();
        if (issuedAt.isAfter(now)) {
            throw new IllegalStateException("META_TOKEN_ISSUED_AT está no futuro: " + issuedAt);
        }
        Instant expiresAt = command.tokenExpiresAt();
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            throw new IllegalStateException(
                    "O token da Meta emitido em %s já venceu. Gere outro no painel da Meta".formatted(issuedAt));
        }
    }
}
