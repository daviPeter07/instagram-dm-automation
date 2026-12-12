package com.syncforge.automation.meta.dto;

public enum ConnectAccountResult {
    CONNECTED,
    /** O banco já tem um token igual ou mais novo. */
    UNCHANGED,
    OWNED_BY_ANOTHER_TENANT
}
