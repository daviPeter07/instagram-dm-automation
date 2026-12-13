package com.syncforge.automation.meta.usecase;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Falta configuração para o botão "Conectar Instagram". Sai como 503, dizendo quais variáveis faltam. */
public class InstagramLoginNotConfiguredException extends ErrorResponseException {

    public InstagramLoginNotConfiguredException(List<String> missing) {
        super(HttpStatus.SERVICE_UNAVAILABLE, ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "O login do Instagram não está configurado. Faltam: " + String.join(", ", missing)), null);
    }
}
