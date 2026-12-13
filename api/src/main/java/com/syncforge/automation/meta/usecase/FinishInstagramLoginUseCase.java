package com.syncforge.automation.meta.usecase;

import com.syncforge.automation.meta.client.AssignedAccount;
import com.syncforge.automation.meta.client.GraphApiClient;
import com.syncforge.automation.meta.client.GraphApiException;
import com.syncforge.automation.meta.client.MetaToken;
import com.syncforge.automation.meta.config.MetaLoginProperties;
import com.syncforge.automation.meta.dto.ConnectAccountCommand;
import com.syncforge.automation.meta.dto.ConnectAccountResult;
import com.syncforge.automation.meta.dto.LoginOutcome;
import com.syncforge.automation.meta.service.LoginStateStore;
import com.syncforge.automation.tenancy.TenantId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Volta da tela de login da Meta: confere o state, troca o código pelo token e conecta cada conta do Instagram
 * liberada. O state é gasto antes de qualquer chamada à Meta, então um link só serve uma vez.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class FinishInstagramLoginUseCase {

    private final MetaLoginProperties properties;
    private final LoginStateStore states;
    private final GraphApiClient graph;
    private final ConnectInstagramAccountUseCase connectAccount;
    private final Clock clock;

    public LoginOutcome execute(String code, String state, String error) {
        if (!properties.missingVariables().isEmpty()) {
            log.error("Login do Instagram sem configuração. Faltam: {}", properties.missingVariables());
            return LoginOutcome.NOT_CONFIGURED;
        }
        Optional<TenantId> tenant = states.consume(state, clock.instant());
        if (tenant.isEmpty()) {
            log.warn("Login do Instagram recusado: o link não existe, já foi usado ou venceu");
            return LoginOutcome.LINK_EXPIRED;
        }
        if (StringUtils.hasText(error)) {
            log.info("Login do Instagram cancelado na tela da Meta");
            return LoginOutcome.CANCELLED;
        }
        if (!StringUtils.hasText(code)) {
            log.warn("Login do Instagram voltou sem código");
            return LoginOutcome.META_REFUSED;
        }

        Instant now = clock.instant();
        MetaToken token;
        List<AssignedAccount> accounts;
        try {
            token = graph.exchangeCode(
                    properties.appId().strip(), properties.appSecret().strip(), properties.redirectUri().strip(), code);
            accounts = graph.assignedInstagramAccounts(token.accessToken());
        } catch (GraphApiException e) {
            log.error("Login do Instagram falhou: {}", e.getMessage());
            return LoginOutcome.META_REFUSED;
        }
        if (accounts.isEmpty()) {
            log.warn("Login do Instagram terminou sem nenhuma conta profissional liberada");
            return LoginOutcome.NO_ACCOUNT;
        }
        return connectAll(tenant.get(), accounts, token, now);
    }

    private LoginOutcome connectAll(TenantId tenant, List<AssignedAccount> accounts, MetaToken token, Instant now) {
        Instant expiresAt = token.expiresIn() == null || token.expiresIn() <= 0
                ? null : now.plusSeconds(token.expiresIn());
        boolean connected = false;
        boolean saveFailed = false;
        for (AssignedAccount account : accounts) {
            ConnectAccountResult result;
            try {
                result = connectAccount.execute(new ConnectAccountCommand(
                        tenant, account.id(), account.username(), token.accessToken(), now, expiresAt));
            } catch (RuntimeException e) {
                // Só a classe: a mensagem de uma falha de criptografia ou do banco pode carregar dados.
                log.error("Conta @{} liberada no login, mas não foi gravada: {}",
                        account.username(), e.getClass().getSimpleName());
                saveFailed = true;
                continue;
            }
            if (result == ConnectAccountResult.OWNED_BY_ANOTHER_TENANT) {
                log.error("Conta @{} pertence a outro tenant; nada foi alterado", account.username());
            } else {
                connected = true;
                log.info("Conta @{} conectada pelo login do Instagram{}", account.username(),
                        expiresAt == null ? ", com token que não vence" : ", com token válido até " + expiresAt);
            }
        }
        if (connected) {
            return LoginOutcome.CONNECTED;
        }
        return saveFailed ? LoginOutcome.SAVE_FAILED : LoginOutcome.OWNED_BY_ANOTHER_TENANT;
    }
}
