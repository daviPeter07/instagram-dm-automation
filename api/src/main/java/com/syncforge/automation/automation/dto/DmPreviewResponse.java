package com.syncforge.automation.automation.dto;

/** @param bytes tamanho no pior caso, com o maior nome de usuário possível */
public record DmPreviewResponse(String text, int bytes, int maxBytes) {}
