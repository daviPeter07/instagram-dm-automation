package com.syncforge.automation.meta.usecase;

import com.syncforge.automation.meta.client.GraphApiClient;
import com.syncforge.automation.meta.client.GraphApiException;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import com.syncforge.automation.meta.service.AccountConnectionService;
import com.syncforge.automation.meta.service.TokenCipher;
import com.syncforge.automation.tenancy.TenantId;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Inscreve a conta nos avisos de comentário. Pode repetir: a Meta trata a inscrição repetida como a mesma. */
@Service
@Slf4j
@RequiredArgsConstructor
public class SubscribeWebhookUseCase {

    private final InstagramAccountRepository accounts;
    private final TokenCipher cipher;
    private final GraphApiClient graphApi;
    private final AccountConnectionService connections;

    /** @throws AccountUnavailableException se não adianta tentar de novo com a conta como está */
    public void execute(TenantId tenantId, UUID accountId) {
        InstagramAccount account = accounts.findByIdAndTenantId(accountId, tenantId.value())
                .filter(InstagramAccount::isConnected)
                .orElseThrow(() -> new AccountUnavailableException("Conta do Instagram ausente ou desconectada"));
        byte[] usedToken = account.getAccessTokenEncrypted();
        try {
            graphApi.subscribeToComments(account.getIgUserId(), cipher.decrypt(usedToken));
        } catch (GraphApiException.InvalidToken e) {
            connections.disconnect(tenantId, accountId, usedToken, e.getMessage());
            throw new AccountUnavailableException(e.getMessage());
        }
        log.info("Conta @{} inscrita nos avisos de comentário", account.getUsername());
    }
}
