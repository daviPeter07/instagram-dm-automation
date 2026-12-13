package com.syncforge.automation.common.exception;

/** Vira 409: o pedido é válido, mas o estado atual não permite. A mensagem vai para o usuário. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
