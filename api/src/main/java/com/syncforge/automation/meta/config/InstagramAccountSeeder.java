package com.syncforge.automation.meta.config;

import com.syncforge.automation.meta.dto.ConnectAccountCommand;
import com.syncforge.automation.meta.dto.ConnectAccountResult;
import com.syncforge.automation.meta.usecase.ConnectInstagramAccountUseCase;
import com.syncforge.automation.tenancy.TenantResolver;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Grava no banco a conta informada no ambiente. Roda só na API, para os dois processos não competirem. */
@Component
@Profile("!worker")
class InstagramAccountSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InstagramAccountSeeder.class);
    private static final int VARIABLE_COUNT = 4;

    private final SeedAccountProperties properties;
    private final TenantResolver tenants;
    private final ConnectInstagramAccountUseCase connectAccount;

    InstagramAccountSeeder(
            SeedAccountProperties properties, TenantResolver tenants, ConnectInstagramAccountUseCase connectAccount) {
        this.properties = properties;
        this.tenants = tenants;
        this.connectAccount = connectAccount;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    void seed() {
        List<String> missing = missingVariables();
        if (missing.size() == VARIABLE_COUNT) {
            log.warn("Nenhuma conta do Instagram configurada (variáveis META_*)");
            return;
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "Conta do Instagram incompleta. Faltam: " + String.join(", ", missing));
        }
        connect();
    }

    private void connect() {
        String username = properties.username();
        ConnectAccountResult result = connectAccount.execute(new ConnectAccountCommand(
                tenants.current(),
                properties.igUserId(),
                username,
                properties.accessToken(),
                properties.tokenIssuedAt()));
        switch (result) {
            case CONNECTED -> log.info("Conta @{} conectada com o token do ambiente", username);
            case UNCHANGED -> log.info("Conta @{} mantida com o token que já está no banco", username);
            case OWNED_BY_ANOTHER_TENANT -> log.error("Conta @{} pertence a outro tenant; nada foi alterado", username);
        }
    }

    private List<String> missingVariables() {
        List<String> missing = new ArrayList<>();
        if (!StringUtils.hasText(properties.igUserId())) {
            missing.add("META_IG_USER_ID");
        }
        if (!StringUtils.hasText(properties.username())) {
            missing.add("META_IG_USERNAME");
        }
        if (!StringUtils.hasText(properties.accessToken())) {
            missing.add("META_ACCESS_TOKEN");
        }
        if (properties.tokenIssuedAt() == null) {
            missing.add("META_TOKEN_ISSUED_AT");
        }
        return missing;
    }
}
