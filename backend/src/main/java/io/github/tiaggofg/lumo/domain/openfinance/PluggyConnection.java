package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.stereotype.AggregateRoot;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class PluggyConnection implements AggregateRoot<UUID> {

    private static final int MAX_LABEL_LENGTH = 80;

    private final UUID id;
    private String label;
    private UUID clientId;
    private String encryptedClientSecret;
    private String encryptedWebhookSecret;
    private UUID defaultBeneficiaryId;
    private boolean active;
    private final Instant createdAt;
    private Instant updatedAt;

    private PluggyConnection(
            UUID id,
            String label,
            UUID clientId,
            String encryptedClientSecret,
            String encryptedWebhookSecret,
            UUID defaultBeneficiaryId,
            boolean active,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.label = validateLabel(label);
        this.clientId = validateClientId(clientId);
        this.encryptedClientSecret = validateEncryptedSecret(encryptedClientSecret);
        this.encryptedWebhookSecret = normalizeOptionalSecret(encryptedWebhookSecret);
        this.defaultBeneficiaryId = defaultBeneficiaryId;
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static PluggyConnection create(
            String label,
            UUID clientId,
            String encryptedClientSecret,
            String encryptedWebhookSecret,
            UUID defaultBeneficiaryId,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        return new PluggyConnection(
                UUID.randomUUID(),
                label,
                clientId,
                encryptedClientSecret,
                encryptedWebhookSecret,
                defaultBeneficiaryId,
                true,
                timestamp,
                timestamp
        );
    }

    public static PluggyConnection reconstitute(
            UUID id,
            String label,
            UUID clientId,
            String encryptedClientSecret,
            String encryptedWebhookSecret,
            UUID defaultBeneficiaryId,
            boolean active,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new PluggyConnection(
                id,
                label,
                clientId,
                encryptedClientSecret,
                encryptedWebhookSecret,
                defaultBeneficiaryId,
                active,
                createdAt,
                updatedAt
        );
    }

    public void update(
            String label,
            UUID clientId,
            String newEncryptedClientSecretOrNull,
            String newEncryptedWebhookSecretOrNull,
            boolean clearWebhookSecret,
            UUID defaultBeneficiaryId,
            Instant now
    ) {
        this.label = validateLabel(label);
        this.clientId = validateClientId(clientId);
        if (newEncryptedClientSecretOrNull != null && !newEncryptedClientSecretOrNull.isBlank()) {
            this.encryptedClientSecret = newEncryptedClientSecretOrNull.trim();
        }
        if (clearWebhookSecret) {
            this.encryptedWebhookSecret = null;
        } else if (newEncryptedWebhookSecretOrNull != null && !newEncryptedWebhookSecretOrNull.isBlank()) {
            this.encryptedWebhookSecret = newEncryptedWebhookSecretOrNull.trim();
        }
        this.defaultBeneficiaryId = defaultBeneficiaryId;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public boolean hasWebhookSecret() {
        return encryptedWebhookSecret != null && !encryptedWebhookSecret.isBlank();
    }

    private static String validateLabel(String value) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException("label", "Connection label must not be blank.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_LABEL_LENGTH) {
            throw new DomainValidationException("label", "Connection label must not exceed " + MAX_LABEL_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static UUID validateClientId(UUID value) {
        if (value == null) {
            throw new DomainValidationException("clientId", "Pluggy clientId is required.");
        }
        return value;
    }

    private static String validateEncryptedSecret(String value) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException("clientSecret", "Pluggy clientSecret is required.");
        }
        return value.trim();
    }

    private static String normalizeOptionalSecret(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    @Override
    public UUID getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public UUID getClientId() {
        return clientId;
    }

    public String getEncryptedClientSecret() {
        return encryptedClientSecret;
    }

    public String getEncryptedWebhookSecret() {
        return encryptedWebhookSecret;
    }

    public UUID getDefaultBeneficiaryId() {
        return defaultBeneficiaryId;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
