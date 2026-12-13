package com.syncforge.automation.meta.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.syncforge.automation.meta.config.MetaLoginProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class StartInstagramLoginUseCaseTests {

    @Test
    void withoutTheConfigurationIdTheButtonExplainsWhatIsMissing() {
        var properties = new MetaLoginProperties(
                "1234567890", "segredo", " ", "https://teste.exemplo/oauth/meta/callback", "http://painel.teste");
        var useCase = new StartInstagramLoginUseCase(properties, null, null, null);

        var error = catchThrowableOfType(InstagramLoginNotConfiguredException.class, useCase::execute);

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(error.getBody().getDetail()).contains("META_LOGIN_CONFIG_ID");
    }
}
