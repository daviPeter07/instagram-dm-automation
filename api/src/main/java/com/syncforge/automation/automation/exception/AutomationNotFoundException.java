package com.syncforge.automation.automation.exception;

import com.syncforge.automation.common.exception.NotFoundException;

public class AutomationNotFoundException extends NotFoundException {

    public AutomationNotFoundException() {
        super("Automação não encontrada");
    }
}
