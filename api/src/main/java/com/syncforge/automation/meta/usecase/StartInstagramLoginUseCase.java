package com.syncforge.automation.meta.usecase;

import com.syncforge.automation.meta.config.MetaLoginProperties;
import com.syncforge.automation.meta.service.LoginStateStore;
import com.syncforge.automation.tenancy.TenantResolver;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Monta o endereço da tela de login da Meta. No login unificado o {@code config_id} substitui o {@code scope}, e o
 * token de usuário do sistema exige {@code response_type=code}.
 */
@Service
@RequiredArgsConstructor
public class StartInstagramLoginUseCase {

    private static final String DIALOG = "https://www.facebook.com/dialog/oauth";

    private final MetaLoginProperties properties;
    private final LoginStateStore states;
    private final TenantResolver tenants;
    private final Clock clock;

    public URI execute() {
        List<String> missing = properties.missingVariables();
        if (!missing.isEmpty()) {
            throw new InstagramLoginNotConfiguredException(missing);
        }
        String state = states.create(tenants.current(), clock.instant());
        return UriComponentsBuilder.fromUriString(DIALOG)
                .queryParam("client_id", "{clientId}")
                .queryParam("config_id", "{configId}")
                .queryParam("redirect_uri", "{redirectUri}")
                .queryParam("response_type", "code")
                .queryParam("override_default_response_type", "true")
                .queryParam("state", "{state}")
                .encode()
                .buildAndExpand(Map.of(
                        "clientId", properties.appId().strip(),
                        "configId", properties.configId().strip(),
                        "redirectUri", properties.redirectUri().strip(),
                        "state", state))
                .toUri();
    }
}
