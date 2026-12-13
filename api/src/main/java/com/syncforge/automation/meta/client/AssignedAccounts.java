package com.syncforge.automation.meta.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record AssignedAccounts(List<AssignedAccount> data) {

    /** Só as que vieram com ID e nome de usuário. */
    List<AssignedAccount> items() {
        return data == null ? List.of() : data.stream()
                .filter(account -> account != null && hasText(account.id()) && hasText(account.username()))
                .toList();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
