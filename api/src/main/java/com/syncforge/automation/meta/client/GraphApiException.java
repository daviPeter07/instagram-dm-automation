package com.syncforge.automation.meta.client;

/** Falha ao falar com a Meta. A mensagem nunca contém o token. */
public class GraphApiException extends RuntimeException {

    GraphApiException(String message) {
        super(message);
    }

    /** O token venceu ou foi revogado: só um token novo resolve. */
    public static class InvalidToken extends GraphApiException {

        InvalidToken(String message) {
            super(message);
        }
    }
}
