package com.syncforge.automation.meta.service;

import com.syncforge.automation.meta.entity.OAuthState;
import com.syncforge.automation.meta.repository.OAuthStateRepository;
import com.syncforge.automation.tenancy.TenantId;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * O state do login: protege a volta da Meta, que chega sem a senha do painel. Só o hash vai para o banco, e cada
 * state é apagado na primeira volta, sirva ou não.
 */
@Service
@RequiredArgsConstructor
public class LoginStateStore {

    static final Duration LIFETIME = Duration.ofMinutes(10);
    private static final int STATE_BYTES = 32;
    private static final int MAX_STATE_LENGTH = 100;

    private final OAuthStateRepository states;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public String create(TenantId tenant, Instant now) {
        states.deleteExpiredBefore(now);
        byte[] raw = new byte[STATE_BYTES];
        random.nextBytes(raw);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        states.save(new OAuthState(tenant, hash(state), now.plus(LIFETIME)));
        return state;
    }

    /** O tenant que começou o login, se o state existe e ainda vale. */
    @Transactional
    public Optional<TenantId> consume(String state, Instant now) {
        if (!StringUtils.hasText(state) || state.length() > MAX_STATE_LENGTH) {
            return Optional.empty();
        }
        return states.findLockedByStateHash(hash(state)).flatMap(found -> {
            states.delete(found);
            return found.isValidAt(now) ? Optional.of(found.getTenantId()) : Optional.empty();
        });
    }

    private static byte[] hash(String state) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(state.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
