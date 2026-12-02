package io.github.tiaggofg.lumo.application.openfinance;

public interface SecretCipherPort {

    boolean isConfigured();

    String encrypt(String plaintext);

    String decrypt(String ciphertext);
}
