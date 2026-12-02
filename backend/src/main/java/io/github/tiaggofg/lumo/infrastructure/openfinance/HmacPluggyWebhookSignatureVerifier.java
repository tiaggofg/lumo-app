package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.WebhookSignatureVerifierPort;
import io.github.tiaggofg.lumo.domain.openfinance.InvalidWebhookSignatureException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@ApplicationScoped
public class HmacPluggyWebhookSignatureVerifier implements WebhookSignatureVerifierPort {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private final OpenFinanceConfig config;

    @Inject
    public HmacPluggyWebhookSignatureVerifier(OpenFinanceConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    @Override
    public void verify(String signatureHeader, byte[] rawBody, String webhookSecret, Instant now) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new InvalidWebhookSignatureException("Webhook secret is not configured for this connection.");
        }
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new InvalidWebhookSignatureException("Missing X-Pluggy-Signature header.");
        }
        Objects.requireNonNull(now, "now must not be null");
        byte[] payload = rawBody != null ? rawBody : new byte[0];

        Long timestamp = null;
        List<String> signatures = new ArrayList<>();
        for (String part : signatureHeader.split(",")) {
            String trimmed = part.trim();
            int eqIndex = trimmed.indexOf('=');
            if (eqIndex <= 0 || eqIndex == trimmed.length() - 1) {
                continue;
            }
            String key = trimmed.substring(0, eqIndex).trim();
            String value = trimmed.substring(eqIndex + 1).trim();
            if ("t".equals(key)) {
                try {
                    timestamp = Long.parseLong(value);
                } catch (NumberFormatException ex) {
                    throw new InvalidWebhookSignatureException("Invalid timestamp in X-Pluggy-Signature header.");
                }
            } else if ("v1".equals(key)) {
                signatures.add(value.toLowerCase(Locale.ROOT));
            }
        }

        if (timestamp == null || signatures.isEmpty()) {
            throw new InvalidWebhookSignatureException("Malformed X-Pluggy-Signature header.");
        }

        long tolerance = Math.max(1, config.webhookToleranceSeconds());
        long diffSeconds = Math.abs(now.getEpochSecond() - timestamp);
        if (diffSeconds > tolerance) {
            throw new InvalidWebhookSignatureException("Webhook signature timestamp is outside allowed tolerance window.");
        }

        String expectedHex = computeSignatureHex(timestamp, payload, webhookSecret);
        byte[] expectedBytes = expectedHex.getBytes(StandardCharsets.UTF_8);

        boolean matched = false;
        for (String candidate : signatures) {
            if (MessageDigest.isEqual(expectedBytes, candidate.getBytes(StandardCharsets.UTF_8))) {
                matched = true;
                break;
            }
        }
        if (!matched) {
            throw new InvalidWebhookSignatureException("Webhook signature mismatch.");
        }
    }

    public static String computeSignatureHex(long timestamp, byte[] rawBody, String webhookSecret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            mac.update(rawBody != null ? rawBody : new byte[0]);
            return HexFormat.of().formatHex(mac.doFinal());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 webhook signature.", ex);
        }
    }
}
