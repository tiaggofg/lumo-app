package io.github.tiaggofg.lumo.application.openfinance;

import java.time.Instant;

public interface WebhookSignatureVerifierPort {

    void verify(String signatureHeader, byte[] rawBody, String webhookSecret, Instant now);
}
