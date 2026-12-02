package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.SecretCipherPort;
import io.github.tiaggofg.lumo.domain.openfinance.OpenFinanceUnavailableException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

@ApplicationScoped
public class AesGcmSecretCipherAdapter implements SecretCipherPort {

    private static final String PREFIX = "v1";
    private static final int MIN_KEY_BYTES = 32;
    private static final int IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final OpenFinanceConfig config;
    private final SecureRandom secureRandom = new SecureRandom();

    @Inject
    public AesGcmSecretCipherAdapter(OpenFinanceConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    @Override
    public boolean isConfigured() {
        return config.encryptionKey()
                .map(String::trim)
                .filter(key -> key.getBytes(StandardCharsets.UTF_8).length >= MIN_KEY_BYTES)
                .isPresent();
    }

    @Override
    public String encrypt(String plaintext) {
        if (plaintext == null) {
            throw new IllegalArgumentException("plaintext must not be null");
        }
        SecretKey secretKey = deriveSecretKey();
        byte[] iv = new byte[IV_LENGTH_BYTES];
        secureRandom.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return PREFIX + ":"
                    + Base64.getEncoder().encodeToString(iv) + ":"
                    + Base64.getEncoder().encodeToString(encrypted);
        } catch (GeneralSecurityException ex) {
            throw new OpenFinanceUnavailableException("Failed to encrypt Open Finance secret.", ex);
        }
    }

    @Override
    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) {
            throw new OpenFinanceUnavailableException("Encrypted Open Finance secret is missing.");
        }
        SecretKey secretKey = deriveSecretKey();
        String[] parts = ciphertext.split(":");
        if (parts.length != 3 || !PREFIX.equals(parts[0])) {
            throw new OpenFinanceUnavailableException("Unsupported Open Finance secret format.");
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] encrypted = Base64.getDecoder().decode(parts[2]);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] decrypted = cipher.doFinal(encrypted);
            return new String(decrypted, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | GeneralSecurityException ex) {
            throw new OpenFinanceUnavailableException("Failed to decrypt Open Finance secret.", ex);
        }
    }

    private SecretKey deriveSecretKey() {
        String rawKey = config.encryptionKey()
                .map(String::trim)
                .filter(key -> key.getBytes(StandardCharsets.UTF_8).length >= MIN_KEY_BYTES)
                .orElseThrow(() -> new OpenFinanceUnavailableException(
                        "Open Finance encryption key (LUMO_OPEN_FINANCE_ENCRYPTION_KEY) is not configured or has fewer than 32 bytes."
                ));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(digest, "AES");
        } catch (GeneralSecurityException ex) {
            throw new OpenFinanceUnavailableException("Failed to initialize AES-256 key.", ex);
        }
    }
}
