package com.syncforge.automation.meta.service;

import com.syncforge.automation.meta.InstagramMessenger;
import com.syncforge.automation.meta.SendResult;
import com.syncforge.automation.meta.client.GraphApiClient;
import com.syncforge.automation.meta.entity.InstagramAccount;
import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Sem transação: a chamada à Meta pode demorar e não deve segurar uma conexão do banco. */
@Service
@RequiredArgsConstructor
class InstagramMessengerService implements InstagramMessenger {

    private final InstagramAccountRepository accounts;
    private final TokenCipher cipher;
    private final GraphApiClient graphApi;
    private final AccountConnectionService connections;

    @Override
    public boolean canSend(TenantId tenantId, UUID accountId) {
        return connectedAccount(tenantId, accountId).isPresent();
    }

    @Override
    public SendResult sendPrivateReply(TenantId tenantId, UUID accountId, String commentId, String text) {
        Optional<InstagramAccount> account = connectedAccount(tenantId, accountId);
        if (account.isEmpty()) {
            return new SendResult.AccountDisconnected("Conta do Instagram ausente ou desconectada");
        }
        byte[] usedToken = account.get().getAccessTokenEncrypted();
        SendResult result =
                graphApi.sendPrivateReply(account.get().getIgUserId(), cipher.decrypt(usedToken), commentId, text);
        if (result instanceof SendResult.AccountDisconnected(String reason)) {
            connections.disconnect(tenantId, accountId, usedToken, reason);
        }
        return result;
    }

    private Optional<InstagramAccount> connectedAccount(TenantId tenantId, UUID accountId) {
        return accounts.findByIdAndTenantId(accountId, tenantId.value()).filter(InstagramAccount::isConnected);
    }
}
