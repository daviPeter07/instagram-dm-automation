package com.syncforge.automation.meta.client;

import com.syncforge.automation.meta.config.GraphApiProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriBuilder;

/** Chamadas à Graph API. O token vai só no cabeçalho, para não aparecer em URLs registradas em log. */
@Component
public class GraphApiClient {

    private static final int INVALID_TOKEN_CODE = 190;

    private final GraphApiProperties properties;
    private final RestClient http;

    GraphApiClient(GraphApiProperties properties) {
        this.properties = properties;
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

    private static GraphApiException translate(RestClientResponseException e, String token) {
        HttpStatusCode status = e.getStatusCode();
        GraphError.Detail error = readError(e);
        if (error == null) {
            return new GraphApiException("A Meta respondeu " + status.value());
        }
        String message = redact(error.message(), token);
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

    /** A Meta às vezes repete o token na mensagem de erro. */
    private static String redact(String text, String token) {
        return text == null ? "sem detalhes" : text.replace(token, "***");
    }
}
