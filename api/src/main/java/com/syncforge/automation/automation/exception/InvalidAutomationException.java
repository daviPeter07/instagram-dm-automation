package com.syncforge.automation.automation.exception;

/** Regra de negócio violada em um campo do formulário. */
public class InvalidAutomationException extends RuntimeException {

    private final String field;

    public InvalidAutomationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
