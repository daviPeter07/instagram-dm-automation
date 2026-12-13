package com.syncforge.automation.meta.service;

import com.syncforge.automation.meta.repository.InstagramAccountRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountConnectionService {

    private static final Logger log = LoggerFactory.getLogger(AccountConnectionService.class);

    private final InstagramAccountRepository accounts;

    AccountConnectionService(InstagramAccountRepository accounts) {
        this.accounts = accounts;
    }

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
