package com.syncforge.automation.common.exception;

/** Vira 404. A mensagem vai para o usuário. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
