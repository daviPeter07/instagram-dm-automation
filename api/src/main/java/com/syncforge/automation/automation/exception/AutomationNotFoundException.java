package com.syncforge.automation.automation.exception;

public class AutomationNotFoundException extends RuntimeException {

    public AutomationNotFoundException() {
        super("Automação não encontrada");
    }
}
