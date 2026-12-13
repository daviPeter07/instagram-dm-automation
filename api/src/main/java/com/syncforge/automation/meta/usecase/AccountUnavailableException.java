package com.syncforge.automation.meta.usecase;

public class AccountUnavailableException extends RuntimeException {

    AccountUnavailableException(String message) {
        super(message);
    }
}
