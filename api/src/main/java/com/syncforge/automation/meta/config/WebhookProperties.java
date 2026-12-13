package com.syncforge.automation.meta.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * @param appSecret chave secreta do app (Configurações do app → Básico), que assina cada aviso.
 *     Sem ela, todo aviso é recusado
 * @param verifyToken senha que a Meta repete ao cadastrar o webhook
 * @param maxBody avisos maiores que isso são recusados sem ler o resto
 */
@ConfigurationProperties(prefix = "app.meta.webhook")
public record WebhookProperties(String appSecret, String verifyToken, @DefaultValue("1MB") DataSize maxBody) {}
