package com.syncforge.automation.meta.service;

import com.syncforge.automation.meta.config.TokenCipherProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Criptografa tokens da Meta com AES-256-GCM.
 *
 * <p>Formato gravado: versão (1 byte) | IV (12 bytes) | texto cifrado + tag. A versão permite
 * trocar a chave ou o algoritmo no futuro sem perder o que já foi gravado.
 */
@Component
public class TokenCipher {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final byte VERSION = 1;
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BYTES = 16;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    TokenCipher(TokenCipherProperties properties) {
        this.key = parseKey(properties.tokenEncryptionKey());
    }

    public byte[] encrypt(String token) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(token.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.allocate(1 + IV_BYTES + encrypted.length)
                    .put(VERSION)
                    .put(iv)
                    .put(encrypted)
                    .array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível criptografar o token", e);
        }
    }

    public String decrypt(byte[] stored) {
        if (stored.length < 1 + IV_BYTES + TAG_BYTES) {
            throw new IllegalStateException("Token gravado está incompleto");
        }
        ByteBuffer buffer = ByteBuffer.wrap(stored);
        byte version = buffer.get();
        if (version != VERSION) {
            throw new IllegalStateException("Token gravado com versão desconhecida: " + version);
        }
        byte[] iv = new byte[IV_BYTES];
        buffer.get(iv);
        byte[] encrypted = new byte[buffer.remaining()];
        buffer.get(encrypted);
        try {
            return new String(cipher(Cipher.DECRYPT_MODE, iv).doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(
                    "Não foi possível ler o token gravado. TOKEN_ENCRYPTION_KEY mudou ou o dado foi alterado", e);
        }
    }

    /** Falso também quando o valor gravado não pode ser lido com a chave atual. */
    public boolean matches(String token, byte[] stored) {
        try {
            return decrypt(stored).equals(token);
        } catch (IllegalStateException e) {
            return false;
        }
    }

    private Cipher cipher(int mode, byte[] iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(mode, key, new GCMParameterSpec(TAG_BYTES * Byte.SIZE, iv));
        return cipher;
    }

    private static SecretKey parseKey(String base64) {
        byte[] bytes = decodeBase64(base64);
        if (bytes.length != KEY_BYTES) {
            throw new IllegalStateException(
                    "TOKEN_ENCRYPTION_KEY precisa ter 32 bytes em Base64. Gere com: openssl rand -base64 32");
        }
        return new SecretKeySpec(bytes, "AES");
    }

    /** Vazio quando o valor não serve; a exceção original citaria parte da chave. */
    private static byte[] decodeBase64(String value) {
        try {
            return value == null ? new byte[0] : Base64.getDecoder().decode(value.strip());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }
}
