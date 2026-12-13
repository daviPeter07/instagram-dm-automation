package com.syncforge.automation.automation.exception;

import com.syncforge.automation.common.exception.ConflictException;

public class AccountNotConnectedException extends ConflictException {

    public AccountNotConnectedException() {
        super("Conecte a conta do Instagram antes de criar automações");
    }
}
