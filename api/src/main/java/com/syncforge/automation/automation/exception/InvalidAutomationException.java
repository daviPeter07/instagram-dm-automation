package com.syncforge.automation.automation.exception;

import lombok.Getter;

/** Regra de negócio violada em um campo do formulário. */
public class InvalidAutomationException extends RuntimeException {

    @Getter
    private final String field;

    public InvalidAutomationException(String field, String message) {
        super(message);
        this.field = field;
    }
}
