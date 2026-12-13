package com.syncforge.automation.leads;

/** Como terminou a DM de um lead. */
public enum LeadStatus {
    CONTACTED,
    FAILED,
    /** Não dá para saber se a DM chegou. */
    UNKNOWN
}
