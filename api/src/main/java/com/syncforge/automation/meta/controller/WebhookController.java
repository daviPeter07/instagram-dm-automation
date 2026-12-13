package com.syncforge.automation.meta.controller;

import com.syncforge.automation.meta.config.WebhookProperties;
import com.syncforge.automation.meta.service.WebhookSignature;
import com.syncforge.automation.meta.usecase.ReceiveWebhookUseCase;
import com.syncforge.automation.meta.usecase.ReceiveWebhookUseCase.InvalidWebhookException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Avisos da Meta. Sem senha do painel: a assinatura de cada aviso é a prova de que veio da Meta. */
@RestController
@RequestMapping("/webhooks/meta")
@Slf4j
@RequiredArgsConstructor
class WebhookController {

    private final WebhookSignature signature;
    private final WebhookProperties properties;
    private final ReceiveWebhookUseCase receive;

    /** A Meta chama ao cadastrar o webhook e espera o {@code hub.challenge} de volta. */
    @GetMapping
    ResponseEntity<?> verify(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String verifyToken,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        if ("subscribe".equals(mode) && challenge != null && signature.isVerifyToken(verifyToken)) {
            return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(challenge);
        }
        log.warn("Cadastro do webhook recusado: a senha não confere");
        return problem(HttpStatus.FORBIDDEN, "A senha do webhook não confere");
    }

    @PostMapping
    ResponseEntity<?> receive(
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String header, HttpServletRequest request)
            throws IOException {
        int max = (int) properties.maxBody().toBytes();
        byte[] body = request.getInputStream().readNBytes(max + 1);
        if (body.length > max) {
            log.warn("Aviso da Meta recusado: maior que {} bytes", max);
            return problem(HttpStatus.PAYLOAD_TOO_LARGE, "Aviso grande demais");
        }
        if (!signature.isValid(body, header)) {
            log.warn("Aviso recusado: assinatura ausente ou inválida");
            return problem(HttpStatus.FORBIDDEN, "Assinatura inválida");
        }
        try {
            receive.execute(body);
        } catch (InvalidWebhookException e) {
            return problem(HttpStatus.BAD_REQUEST, e.getMessage());
        }
        return ResponseEntity.ok().build();
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
        return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status, detail));
    }
}
