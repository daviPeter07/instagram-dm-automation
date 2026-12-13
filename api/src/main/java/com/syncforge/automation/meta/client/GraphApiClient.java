package com.syncforge.automation.meta.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.syncforge.automation.meta.SendResult;
import com.syncforge.automation.meta.config.GraphApiProperties;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Chamadas à Graph API. O token vai só no cabeçalho, para não aparecer em URLs registradas em log. */
@Component
public class GraphApiClient {

    private static final int INVALID_TOKEN_CODE = 190;
    /** Limites de chamadas da Graph API e do Instagram. */
    private static final Set<Integer> RATE_LIMIT_CODES = Set.of(4, 17, 32, 613, 80002, 80006);

    private final GraphApiProperties properties;
    private final RestClient http;

    private final JsonMapper json;

    GraphApiClient(GraphApiProperties properties, JsonMapper json) {
        this.properties = properties;
        this.json = json;
        var requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build());
        requestFactory.setReadTimeout(properties.readTimeout());
        this.http = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    public FetchedMedia fetchMedia(String igUserId, String token) {
        List<GraphMedia> items = new ArrayList<>();
        String cursor = null;
        do {
            GraphMediaPage page = fetchMediaPage(igUserId, token, cursor);
            items.addAll(page.items());
            cursor = page.nextCursor();
        } while (cursor != null && items.size() < properties.maxPosts());
        return new FetchedMedia(items, cursor == null);
    }

    private GraphMediaPage fetchMediaPage(String igUserId, String token, String cursor) {
        return get(GraphMediaPage.class, token, uri -> {
            uri.path("/{version}/{user}/media")
                    .queryParam("fields", properties.mediaFields())
                    .queryParam("limit", properties.pageSize());
            if (cursor != null) {
                uri.queryParam("after", "{after}");
                return uri.build(properties.version(), igUserId, cursor);
            }
            return uri.build(properties.version(), igUserId);
        });
    }

    /** Pede à Meta os avisos de comentário desta conta. O webhook precisa estar configurado no app. */
    public void subscribeToComments(String igUserId, String token) {
        call(HttpMethod.POST, Map.class, token, uri -> uri.path("/{version}/{user}/subscribed_apps")
                .queryParam("subscribed_fields", "comments")
                .build(properties.version(), igUserId));
    }

    /**
     * Troca o código da volta do login pelo token. O segredo e o código vão na URL porque é assim que a Meta pede;
     * por isso nenhuma mensagem de erro daqui leva a URL nem esses valores.
     */
    public MetaToken exchangeCode(String appId, String appSecret, String redirectUri, String code) {
        MetaToken token;
        try {
            token = http.get()
                    .uri(uri -> uri.path("/{version}/oauth/access_token")
                            .queryParam("client_id", "{clientId}")
                            .queryParam("client_secret", "{secret}")
                            .queryParam("redirect_uri", "{redirectUri}")
                            .queryParam("code", "{code}")
                            .build(Map.of(
                                    "version", properties.version(),
                                    "clientId", appId,
                                    "secret", appSecret,
                                    "redirectUri", redirectUri,
                                    "code", code)))
                    .retrieve()
                    .body(MetaToken.class);
        } catch (RestClientResponseException e) {
            throw translate(e, appSecret, code);
        } catch (RestClientException e) {
            throw new GraphApiException("Sem resposta válida da Meta ao trocar o código: " + e.getClass().getSimpleName());
        }
        if (token == null || token.accessToken() == null || token.accessToken().isBlank()) {
            throw new GraphApiException("A Meta não devolveu o token");
        }
        return token;
    }

    /** Contas do Instagram que a pessoa liberou no login. Com o token de usuário do sistema, {@code /me} é ele. */
    public List<AssignedAccount> assignedInstagramAccounts(String token) {
        AssignedAccounts accounts = get(AssignedAccounts.class, token, uri -> uri
                .path("/{version}/me/assigned_instagram_accounts")
                .queryParam("fields", "id,username")
                .build(properties.version()));
        return accounts.items();
    }

    /** Resposta privada ao comentário. Nunca lança exceção: cada desfecho vira um {@link SendResult}. */
    public SendResult sendPrivateReply(String igUserId, String token, String commentId, String text) {
        return send(token, uri -> uri.path("/{version}/{user}/messages").build(properties.version(), igUserId),
                Map.of("recipient", Map.of("comment_id", commentId), "message", Map.of("text", text)),
                SentMessage.class);
    }

    /** Resposta pública embaixo do comentário. Nunca lança exceção: cada desfecho vira um {@link SendResult}. */
    public SendResult replyToComment(String token, String commentId, String text) {
        return send(token, uri -> uri.path("/{version}/{comment}/replies").build(properties.version(), commentId),
                Map.of("message", text), CreatedComment.class);
    }

    private SendResult send(
            String token, Function<UriBuilder, URI> uri, Map<String, ?> body, Class<? extends SentId> answer) {
        String request;
        try {
            request = json.writeValueAsString(body);
        } catch (JacksonException e) {
            return new SendResult.Rejected("Não deu para montar a mensagem");
        }
        ResponseEntity<String> response;
        try {
            response = http.post()
                    .uri(uri)
                    .headers(headers -> headers.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toEntity(String.class);
        } catch (RestClientResponseException e) {
            return refusal(e, token);
        } catch (RestClientException e) {
            return noAnswer(e, token);
        } catch (RuntimeException e) {
            return new SendResult.Unknown("Erro inesperado ao falar com a Meta: " + e.getClass().getSimpleName());
        }
        if (!response.getStatusCode().is2xxSuccessful()) {
            return new SendResult.Unknown("A Meta respondeu " + response.getStatusCode().value());
        }
        return new SendResult.Sent(sentId(response.getBody(), answer));
    }

    /**
     * A Meta respondeu com erro. Um 5xx nunca prova que a DM não saiu, então vira desconhecido; só o limite de
     * chamadas e os erros que a Meta marca como passageiros podem ser tentados de novo.
     */
    private static SendResult refusal(RestClientResponseException e, String token) {
        int status = e.getStatusCode().value();
        GraphError.Detail error = readError(e);
        if (error == null) {
            String reason = "A Meta respondeu " + status + " sem explicação";
            return status == 429 ? new SendResult.TryAgain(reason)
                    : status >= 500 ? new SendResult.Unknown(reason)
                    : new SendResult.Rejected(reason);
        }
        String reason = "A Meta respondeu %d (código %s): %s".formatted(status, error.code(), redact(error.message(), token));
        if (error.code() != null && error.code() == INVALID_TOKEN_CODE) {
            return new SendResult.AccountDisconnected(reason);
        }
        if (status >= 500) {
            return new SendResult.Unknown(reason);
        }
        if (status == 429
                || (error.code() != null && RATE_LIMIT_CODES.contains(error.code()))
                || Boolean.TRUE.equals(error.isTransient())) {
            return new SendResult.TryAgain(reason);
        }
        return new SendResult.Rejected(reason);
    }

    /** Sem resposta: só é seguro tentar de novo se a conexão nem chegou a abrir. */
    private static SendResult noAnswer(RestClientException e, String token) {
        String reason = "Sem resposta da Meta: " + redact(e.getMessage(), token);
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException
                    || cause instanceof UnknownHostException
                    || cause instanceof HttpConnectTimeoutException) {
                return new SendResult.TryAgain(reason);
            }
        }
        return new SendResult.Unknown(reason);
    }

    private String sentId(String body, Class<? extends SentId> answer) {
        try {
            return body == null ? null : json.readValue(body, answer).sentId();
        } catch (JacksonException unreadable) {
            return null;
        }
    }

    private interface SentId {
        String sentId();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SentMessage(@JsonProperty("message_id") String sentId) implements SentId {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CreatedComment(@JsonProperty("id") String sentId) implements SentId {}

    private <T> T get(Class<T> type, String token, Function<UriBuilder, URI> uri) {
        return call(HttpMethod.GET, type, token, uri);
    }

    private <T> T call(HttpMethod method, Class<T> type, String token, Function<UriBuilder, URI> uri) {
        T body;
        try {
            body = http.method(method).uri(uri).headers(headers -> headers.setBearerAuth(token)).retrieve().body(type);
        } catch (RestClientResponseException e) {
            throw translate(e, token);
        } catch (RestClientException e) {
            throw new GraphApiException("Sem resposta válida da Meta: " + redact(e.getMessage(), token));
        }
        if (body == null) {
            throw new GraphApiException("A Meta respondeu sem conteúdo");
        }
        return body;
    }

    private static GraphApiException translate(RestClientResponseException e, String... secrets) {
        HttpStatusCode status = e.getStatusCode();
        GraphError.Detail error = readError(e);
        if (error == null) {
            return new GraphApiException("A Meta respondeu " + status.value());
        }
        String message = redact(error.message(), secrets);
        if (error.code() != null && error.code() == INVALID_TOKEN_CODE) {
            return new GraphApiException.InvalidToken("A Meta recusou o token: " + message);
        }
        return new GraphApiException(
                "A Meta respondeu %d (código %s): %s".formatted(status.value(), error.code(), message));
    }

    private static GraphError.Detail readError(RestClientResponseException e) {
        try {
            GraphError body = e.getResponseBodyAs(GraphError.class);
            return body == null ? null : body.error();
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** A Meta às vezes repete o token (ou o código e o segredo) na mensagem de erro. */
    private static String redact(String text, String... secrets) {
        if (text == null) {
            return "sem detalhes";
        }
        String redacted = text;
        for (String secret : secrets) {
            if (secret != null && !secret.isEmpty()) {
                redacted = redacted.replace(secret, "***");
            }
        }
        return redacted;
    }
}
