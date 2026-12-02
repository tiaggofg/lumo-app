package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "bank_items")
public class BankItemJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "pluggy_connection_id", nullable = false)
    private UUID pluggyConnectionId;

    @Column(name = "external_item_id", nullable = false, length = 64)
    private String externalItemId;

    @Column(name = "connector_id")
    private Integer connectorId;

    @Column(name = "connector_name", nullable = false, length = 120)
    private String connectorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_status", nullable = false, length = 32)
    private BankItemExecutionStatus executionStatus;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Column(name = "last_remote_trigger_at")
    private Instant lastRemoteTriggerAt;

    @Column(name = "last_error_message", length = 500)
    private String lastErrorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BankItemJpaEntity() {
    }

    public static BankItemJpaEntity fromDomain(BankItem domain) {
        BankItemJpaEntity e = new BankItemJpaEntity();
        e.id = domain.getId();
        e.pluggyConnectionId = domain.getPluggyConnectionId();
        e.externalItemId = domain.getExternalItemId();
        e.connectorId = domain.getConnectorId();
        e.connectorName = domain.getConnectorName();
        e.executionStatus = domain.getExecutionStatus();
        e.lastSyncedAt = domain.getLastSyncedAt();
        e.lastRemoteTriggerAt = domain.getLastRemoteTriggerAt();
        e.lastErrorMessage = domain.getLastErrorMessage();
        e.createdAt = domain.getCreatedAt();
        e.updatedAt = domain.getUpdatedAt();
        return e;
    }

    public BankItem toDomain() {
        return BankItem.reconstitute(
                id, pluggyConnectionId, externalItemId, connectorId, connectorName,
                executionStatus, lastSyncedAt, lastRemoteTriggerAt, lastErrorMessage,
                createdAt, updatedAt
        );
    }

    public UUID getId() {
        return id;
    }
}
