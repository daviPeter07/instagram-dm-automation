package com.syncforge.automation.meta.service;

import com.syncforge.automation.meta.config.WebhookProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Confere que o aviso veio da Meta. As comparações levam o mesmo tempo, acertando ou não. */
@Component
@RequiredArgsConstructor
public class WebhookSignature {

    private static final String PREFIX = "sha256=";

    private final WebhookProperties properties;

    /** @param header valor de {@code X-Hub-Signature-256}, calculado sobre os bytes exatos do corpo */
    public boolean isValid(byte[] body, String header) {
        if (!StringUtils.hasText(properties.appSecret()) || header == null || !header.startsWith(PREFIX)) {
            return false;
        }
        byte[] received;
        try {
            received = HexFormat.of().parseHex(header.substring(PREFIX.length()));
        } catch (IllegalArgumentException notHex) {
            return false;
        }
        return MessageDigest.isEqual(hmac(properties.appSecret(), body), received);
    }

    public boolean isVerifyToken(String token) {
        return StringUtils.hasText(properties.verifyToken())
                && token != null
                && MessageDigest.isEqual(
                        properties.verifyToken().getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] hmac(String secret, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(body);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 indisponível", e);
        }
    }
}
