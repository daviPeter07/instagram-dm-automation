package com.syncforge.automation.meta.usecase;

import com.syncforge.automation.meta.client.FetchedMedia;
import com.syncforge.automation.meta.client.GraphApiClient;
import com.syncforge.automation.meta.client.GraphApiException;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import com.syncforge.automation.meta.service.AccountConnectionService;
import com.syncforge.automation.meta.service.MediaCatalogService;
import com.syncforge.automation.meta.service.TokenCipher;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Busca os posts da conta na Meta e atualiza a lista do painel.
 *
 * <p>Não abre transação aqui: a chamada à Meta pode demorar e não deve segurar uma conexão do banco.
 */
@Service
public class SyncMediaUseCase {

    private final InstagramAccountRepository accounts;
    private final TokenCipher cipher;
    private final GraphApiClient graphApi;
    private final MediaCatalogService catalog;
    private final AccountConnectionService connections;

    SyncMediaUseCase(
            InstagramAccountRepository accounts,
            TokenCipher cipher,
            GraphApiClient graphApi,
            MediaCatalogService catalog,
            AccountConnectionService connections) {
        this.accounts = accounts;
        this.cipher = cipher;
        this.graphApi = graphApi;
        this.catalog = catalog;
        this.connections = connections;
    }

    /** @throws AccountUnavailableException se não adianta tentar de novo com a conta como está */
    public void execute(TenantId tenantId, UUID accountId) {
        InstagramAccount account = accounts.findByIdAndTenantId(accountId, tenantId.value())
                .filter(InstagramAccount::isConnected)
                .orElseThrow(() -> new AccountUnavailableException("Conta do Instagram ausente ou desconectada"));
        byte[] usedToken = account.getAccessTokenEncrypted();

        Instant startedAt = Instant.now();
        FetchedMedia fetched;
        try {
            fetched = graphApi.fetchMedia(account.getIgUserId(), cipher.decrypt(usedToken));
        } catch (GraphApiException.InvalidToken e) {
            connections.disconnect(tenantId, accountId, usedToken, e.getMessage());
            throw new AccountUnavailableException(e.getMessage());
        }
        catalog.store(tenantId, accountId, fetched, startedAt);
    }
}
