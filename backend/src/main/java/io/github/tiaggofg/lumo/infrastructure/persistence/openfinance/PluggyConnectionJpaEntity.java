package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pluggy_connections")
public class PluggyConnectionJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "label", nullable = false, length = 80)
    private String label;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "client_secret_enc", nullable = false, columnDefinition = "TEXT")
    private String clientSecretEnc;

    @Column(name = "webhook_secret_enc", columnDefinition = "TEXT")
    private String webhookSecretEnc;

    @Column(name = "default_beneficiary_id")
    private UUID defaultBeneficiaryId;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PluggyConnectionJpaEntity() {
    }

    public static PluggyConnectionJpaEntity fromDomain(PluggyConnection domain) {
        PluggyConnectionJpaEntity e = new PluggyConnectionJpaEntity();
        e.id = domain.getId();
        e.label = domain.getLabel();
        e.clientId = domain.getClientId();
        e.clientSecretEnc = domain.getEncryptedClientSecret();
        e.webhookSecretEnc = domain.getEncryptedWebhookSecret();
        e.defaultBeneficiaryId = domain.getDefaultBeneficiaryId();
        e.active = domain.isActive();
        e.createdAt = domain.getCreatedAt();
        e.updatedAt = domain.getUpdatedAt();
        return e;
    }

    public PluggyConnection toDomain() {
        return PluggyConnection.reconstitute(
                id, label, clientId, clientSecretEnc, webhookSecretEnc,
                defaultBeneficiaryId, active, createdAt, updatedAt
        );
    }

    public UUID getId() {
        return id;
    }
}
