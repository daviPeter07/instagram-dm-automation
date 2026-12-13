package com.syncforge.automation.common.dto;

/** Erro de um campo do formulário, dentro de {@code errors} na resposta 400. */
public record FieldError(String field, String message) {}
