package com.syncforge.automation.common.exception;

import lombok.Getter;

/** Vira 400 com o erro no campo, para o formulário mostrar no lugar certo. */
public class FieldValidationException extends RuntimeException {

    @Getter
    private final String field;

    public FieldValidationException(String field, String message) {
        super(message);
        this.field = field;
    }
}
