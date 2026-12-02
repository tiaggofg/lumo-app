package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.stereotype.AggregateRoot;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class BankItem implements AggregateRoot<UUID> {

    private static final int MAX_EXTERNAL_ID_LENGTH = 64;
    private static final int MAX_CONNECTOR_NAME_LENGTH = 120;
    private static final int MAX_ERROR_MESSAGE_LENGTH = 500;

    private final UUID id;
    private final UUID pluggyConnectionId;
    private final String externalItemId;
    private Integer connectorId;
    private String connectorName;
    private BankItemExecutionStatus executionStatus;
    private Instant lastSyncedAt;
    private Instant lastRemoteTriggerAt;
    private String lastErrorMessage;
    private final Instant createdAt;
    private Instant updatedAt;

    private BankItem(
            UUID id,
            UUID pluggyConnectionId,
            String externalItemId,
            Integer connectorId,
            String connectorName,
            BankItemExecutionStatus executionStatus,
            Instant lastSyncedAt,
            Instant lastRemoteTriggerAt,
            String lastErrorMessage,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        if (pluggyConnectionId == null) {
            throw new DomainValidationException("pluggyConnectionId", "Pluggy connection id is required.");
        }
        this.pluggyConnectionId = pluggyConnectionId;
        this.externalItemId = validateExternalItemId(externalItemId);
        this.connectorId = connectorId;
        this.connectorName = validateConnectorName(connectorName);
        this.executionStatus = executionStatus != null ? executionStatus : BankItemExecutionStatus.CREATED;
        this.lastSyncedAt = lastSyncedAt;
        this.lastRemoteTriggerAt = lastRemoteTriggerAt;
        this.lastErrorMessage = truncateError(lastErrorMessage);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static BankItem create(
            UUID pluggyConnectionId,
            String externalItemId,
            Integer connectorId,
            String connectorName,
            BankItemExecutionStatus executionStatus,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        return new BankItem(
                UUID.randomUUID(),
                pluggyConnectionId,
                externalItemId,
                connectorId,
                connectorName,
                executionStatus,
                null,
                null,
                null,
                timestamp,
                timestamp
        );
    }

    public static BankItem reconstitute(
            UUID id,
            UUID pluggyConnectionId,
            String externalItemId,
            Integer connectorId,
            String connectorName,
            BankItemExecutionStatus executionStatus,
            Instant lastSyncedAt,
            Instant lastRemoteTriggerAt,
            String lastErrorMessage,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new BankItem(
                id,
                pluggyConnectionId,
                externalItemId,
                connectorId,
                connectorName,
                executionStatus,
                lastSyncedAt,
                lastRemoteTriggerAt,
                lastErrorMessage,
                createdAt,
                updatedAt
        );
    }

    public boolean canTriggerRemoteRefresh(Instant now, Duration cooldown) {
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(cooldown, "cooldown must not be null");
        if (lastRemoteTriggerAt == null) {
            return true;
        }
        return !now.isBefore(lastRemoteTriggerAt.plus(cooldown));
    }

    public void recordRemoteTrigger(Instant now) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        this.lastRemoteTriggerAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void markSyncSucceeded(
            String connectorName,
            Integer connectorId,
            BankItemExecutionStatus executionStatus,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        if (connectorName != null && !connectorName.isBlank()) {
            this.connectorName = validateConnectorName(connectorName);
        }
        if (connectorId != null) {
            this.connectorId = connectorId;
        }
        if (executionStatus != null) {
            this.executionStatus = executionStatus;
        }
        this.lastSyncedAt = timestamp;
        this.lastErrorMessage = null;
        this.updatedAt = timestamp;
    }

    public void markSyncFailed(BankItemExecutionStatus executionStatus, String errorMessage, Instant now) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        this.executionStatus = executionStatus != null ? executionStatus : BankItemExecutionStatus.ERROR;
        this.lastErrorMessage = truncateError(errorMessage);
        this.updatedAt = timestamp;
    }

    public void updateExecutionStatus(BankItemExecutionStatus executionStatus, String errorMessage, Instant now) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        this.executionStatus = Objects.requireNonNull(executionStatus, "executionStatus must not be null");
        this.lastErrorMessage = truncateError(errorMessage);
        this.updatedAt = timestamp;
    }

    private static String validateExternalItemId(String value) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException("externalItemId", "Pluggy itemId must not be blank.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_EXTERNAL_ID_LENGTH) {
            throw new DomainValidationException("externalItemId", "Pluggy itemId must not exceed " + MAX_EXTERNAL_ID_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static String validateConnectorName(String value) {
        if (value == null || value.isBlank()) {
            return "Instituição Financeira";
        }
        String trimmed = value.trim();
        return trimmed.length() > MAX_CONNECTOR_NAME_LENGTH
                ? trimmed.substring(0, MAX_CONNECTOR_NAME_LENGTH)
                : trimmed;
    }

    private static String truncateError(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > MAX_ERROR_MESSAGE_LENGTH
                ? trimmed.substring(0, MAX_ERROR_MESSAGE_LENGTH)
                : trimmed;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public UUID getPluggyConnectionId() {
        return pluggyConnectionId;
    }

    public String getExternalItemId() {
        return externalItemId;
    }

    public Integer getConnectorId() {
        return connectorId;
    }

    public String getConnectorName() {
        return connectorName;
    }

    public BankItemExecutionStatus getExecutionStatus() {
        return executionStatus;
    }

    public Instant getLastSyncedAt() {
        return lastSyncedAt;
    }

    public Instant getLastRemoteTriggerAt() {
        return lastRemoteTriggerAt;
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
