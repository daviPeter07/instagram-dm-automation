package com.syncforge.automation.automation.exception;

public class AccountNotConnectedException extends RuntimeException {

    public AccountNotConnectedException() {
        super("Conecte a conta do Instagram antes de criar automações");
    }
}
