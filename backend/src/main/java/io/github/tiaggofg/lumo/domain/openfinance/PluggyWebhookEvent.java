package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record PluggyWebhookEvent(
        UUID id,
        UUID pluggyConnectionId,
        String eventId,
        String eventType,
        String externalItemId,
        Instant receivedAt
) {
    public PluggyWebhookEvent {
        id = Objects.requireNonNull(id, "id must not be null");
        pluggyConnectionId = Objects.requireNonNull(pluggyConnectionId, "pluggyConnectionId must not be null");
        if (eventId == null || eventId.isBlank()) {
            throw new DomainValidationException("eventId", "Webhook eventId is required.");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new DomainValidationException("eventType", "Webhook eventType is required.");
        }
        eventId = eventId.trim();
        eventType = eventType.trim();
        externalItemId = (externalItemId == null || externalItemId.isBlank()) ? null : externalItemId.trim();
        receivedAt = Objects.requireNonNull(receivedAt, "receivedAt must not be null");
    }

    public static PluggyWebhookEvent create(
            UUID pluggyConnectionId,
            String eventId,
            String eventType,
            String externalItemId,
            Instant now
    ) {
        return new PluggyWebhookEvent(UUID.randomUUID(), pluggyConnectionId, eventId, eventType, externalItemId, now);
    }
}
