package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pluggy_webhook_events")
public class PluggyWebhookEventJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "pluggy_connection_id", nullable = false)
    private UUID pluggyConnectionId;

    @Column(name = "event_id", nullable = false, length = 120)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "external_item_id", length = 64)
    private String externalItemId;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    protected PluggyWebhookEventJpaEntity() {
    }

    public static PluggyWebhookEventJpaEntity fromDomain(PluggyWebhookEvent domain) {
        PluggyWebhookEventJpaEntity e = new PluggyWebhookEventJpaEntity();
        e.id = domain.id();
        e.pluggyConnectionId = domain.pluggyConnectionId();
        e.eventId = domain.eventId();
        e.eventType = domain.eventType();
        e.externalItemId = domain.externalItemId();
        e.receivedAt = domain.receivedAt();
        return e;
    }

    public PluggyWebhookEvent toDomain() {
        return new PluggyWebhookEvent(id, pluggyConnectionId, eventId, eventType, externalItemId, receivedAt);
    }
}
