package com.syncforge.automation.meta.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Conta profissional do Instagram liberada no login. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AssignedAccount(String id, String username) {}
