package com.syncforge.automation.meta.service;

import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class AccountConnectionService {

    private final InstagramAccountRepository accounts;

    /** Desconecta a conta, a menos que o token recusado já tenha sido trocado por outro. */
    @Transactional
    public void disconnect(TenantId tenantId, UUID accountId, byte[] refusedToken, String reason) {
        accounts.findByIdAndTenantId(accountId, tenantId.value())
                .filter(account -> account.usesToken(refusedToken))
                .ifPresent(account -> {
                    account.disconnect(reason);
                    log.error("Conta @{} desconectada: {}", account.getUsername(), reason);
                });
    }
}
