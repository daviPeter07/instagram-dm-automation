package com.syncforge.automation.meta.controller;

import com.syncforge.automation.meta.config.MetaLoginProperties;
import com.syncforge.automation.meta.dto.LoginOutcome;
import com.syncforge.automation.meta.dto.LoginUrlResponse;
import com.syncforge.automation.meta.usecase.FinishInstagramLoginUseCase;
import com.syncforge.automation.meta.usecase.StartInstagramLoginUseCase;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Botão "Conectar Instagram". O início passa pelo painel, atrás da senha; a volta vem da Meta direto para cá, por
 * isso é pública no Caddy e protegida pelo state.
 */
@RestController
@RequiredArgsConstructor
class InstagramLoginController {

    private final StartInstagramLoginUseCase startLogin;
    private final FinishInstagramLoginUseCase finishLogin;
    private final MetaLoginProperties properties;

    @PostMapping("/api/instagram/login")
    LoginUrlResponse start() {
        return new LoginUrlResponse(startLogin.execute().toString());
    }

    /** Sempre volta para o painel; o que veio da Meta nunca é repetido no endereço. */
    @GetMapping("/oauth/meta/callback")
    ResponseEntity<Void> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        LoginOutcome outcome = finishLogin.execute(code, state, error);
        return ResponseEntity.status(HttpStatus.FOUND).location(properties.panelAddress(outcome)).build();
    }
}
