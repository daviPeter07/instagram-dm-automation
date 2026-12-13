package com.syncforge.automation.automation.service;

import com.syncforge.automation.automation.entity.DirectMessage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Monta a DM final. A prévia do painel e o envio usam este mesmo código. */
@Component
public class DirectMessageComposer {

    /** Limite da Meta para o texto de uma mensagem. */
    public static final int MAX_BYTES = 1000;

    private static final String USERNAME = "{username}";
    private static final String LONGEST_USERNAME = "x".repeat(30);

    public String compose(DirectMessage message, String username) {
        List<String> parts = new ArrayList<>();
        parts.add(message.text() == null ? "" : message.text().replace(USERNAME, username));
        if (StringUtils.hasText(message.productUrl())) {
            parts.add(withUtm(message));
        }
        if (StringUtils.hasText(message.whatsappNumber())) {
            parts.add("WhatsApp: " + whatsappLink(message));
        }
        return String.join("\n\n", parts);
    }

    /** Tamanho no pior caso, com o maior nome de usuário que o Instagram permite. */
    public int maxBytes(DirectMessage message) {
        return compose(message, LONGEST_USERNAME).getBytes(StandardCharsets.UTF_8).length;
    }

    private static String whatsappLink(DirectMessage message) {
        String link = "https://wa.me/" + message.whatsappNumber();
        return StringUtils.hasText(message.whatsappMessage())
                ? link + "?text=" + encode(message.whatsappMessage())
                : link;
    }

    /** Acrescenta os UTMs sem mexer no que o link já tinha. */
    private static String withUtm(DirectMessage message) {
        String url = message.productUrl();
        int hash = url.indexOf('#');
        String fragment = hash < 0 ? "" : url.substring(hash);
        String base = hash < 0 ? url : url.substring(0, hash);

        base = withParameter(base, "utm_source", message.utmSource());
        base = withParameter(base, "utm_medium", message.utmMedium());
        base = withParameter(base, "utm_campaign", message.utmCampaign());
        return base + fragment;
    }

    private static String withParameter(String url, String name, String value) {
        if (!StringUtils.hasText(value) || url.contains("?" + name + "=") || url.contains("&" + name + "=")) {
            return url;
        }
        String separator = !url.contains("?") ? "?" : url.endsWith("?") || url.endsWith("&") ? "" : "&";
        return url + separator + name + "=" + encode(value);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
