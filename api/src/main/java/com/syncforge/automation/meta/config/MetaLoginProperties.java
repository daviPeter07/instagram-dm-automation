package com.syncforge.automation.meta.config;

import com.syncforge.automation.meta.dto.LoginOutcome;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;

/**
 * Botão "Conectar Instagram" (login unificado da Meta).
 *
 * @param appId ID do app (Configurações do app → Básico)
 * @param appSecret chave secreta do mesmo app; é a mesma {@code META_APP_SECRET} do webhook
 * @param configId ID da configuração de login (token de usuário do sistema)
 * @param redirectUri endereço público e HTTPS da rota {@code /oauth/meta/callback}, igual ao cadastrado na Meta
 * @param panelUrl para onde o navegador volta depois do login
 */
@ConfigurationProperties(prefix = "app.meta.login")
public record MetaLoginProperties(
        String appId,
        String appSecret,
        String configId,
        String redirectUri,
        @DefaultValue("http://localhost:3000") String panelUrl) {

    /** Nomes das variáveis de ambiente que faltam para o botão funcionar. */
    public List<String> missingVariables() {
        List<String> missing = new ArrayList<>();
        if (!StringUtils.hasText(appId)) {
            missing.add("META_APP_ID");
        }
        if (!StringUtils.hasText(appSecret)) {
            missing.add("META_APP_SECRET");
        }
        if (!StringUtils.hasText(configId)) {
            missing.add("META_LOGIN_CONFIG_ID");
        }
        if (!StringUtils.hasText(redirectUri)) {
            missing.add("META_OAUTH_REDIRECT_URI");
        }
        return missing;
    }

    /** Tela Conta do painel, com o resultado do login. */
    public URI panelAddress(LoginOutcome outcome) {
        String base = panelUrl.endsWith("/") ? panelUrl.substring(0, panelUrl.length() - 1) : panelUrl;
        return URI.create(base + "/conta?instagram=" + outcome.query());
    }

    @Override
    public String toString() {
        return "MetaLoginProperties[appId=%s, appSecret=***, configId=%s, redirectUri=%s, panelUrl=%s]"
                .formatted(appId, configId, redirectUri, panelUrl);
    }
}
