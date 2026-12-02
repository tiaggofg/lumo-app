package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.catalog.BeneficiaryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.OpenFinanceUnavailableException;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Command
public class ManagePluggyConnectionUseCase {

    private final PluggyConnectionRepository connectionRepository;
    private final BankItemRepository bankItemRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final PluggyClientPort pluggyClient;
    private final SecretCipherPort secretCipher;
    private final PluggyApiKeyCacheService apiKeyCache;
    private final OpenFinanceSettingsPort settings;
    private final Clock clock;

    @Inject
    public ManagePluggyConnectionUseCase(
            PluggyConnectionRepository connectionRepository,
            BankItemRepository bankItemRepository,
            BeneficiaryRepository beneficiaryRepository,
            PluggyClientPort pluggyClient,
            SecretCipherPort secretCipher,
            PluggyApiKeyCacheService apiKeyCache,
            OpenFinanceSettingsPort settings,
            Clock clock
    ) {
        this.connectionRepository = Objects.requireNonNull(connectionRepository);
        this.bankItemRepository = Objects.requireNonNull(bankItemRepository);
        this.beneficiaryRepository = Objects.requireNonNull(beneficiaryRepository);
        this.pluggyClient = Objects.requireNonNull(pluggyClient);
        this.secretCipher = Objects.requireNonNull(secretCipher);
        this.apiKeyCache = Objects.requireNonNull(apiKeyCache);
        this.settings = Objects.requireNonNull(settings);
        this.clock = Objects.requireNonNull(clock);
    }

    public ConnectionsListView list() {
        List<ConnectionView> views = connectionRepository.findAll().stream()
                .map(this::toView)
                .toList();
        return new ConnectionsListView(secretCipher.isConfigured(), views);
    }

    public ConnectionView create(CreateConnectionCommand command) {
        ensureCipherConfigured();
        if (command.clientId() == null) {
            throw new DomainValidationException("clientId", "Pluggy clientId is required.");
        }
        if (command.clientSecret() == null || command.clientSecret().isBlank()) {
            throw new DomainValidationException("clientSecret", "Pluggy clientSecret is required.");
        }
        if (connectionRepository.findByClientId(command.clientId()).isPresent()) {
            throw new ResourceConflictException("Já existe uma conexão cadastrada para este clientId.");
        }
        validateBeneficiaryIfPresent(command.defaultBeneficiaryId());

        String trimmedSecret = command.clientSecret().trim();
        String apiKey = pluggyClient.authenticate(command.clientId(), trimmedSecret);

        String encClientSecret = secretCipher.encrypt(trimmedSecret);
        String encWebhookSecret = (command.webhookSecret() != null && !command.webhookSecret().isBlank())
                ? secretCipher.encrypt(command.webhookSecret().trim())
                : null;

        PluggyConnection created = PluggyConnection.create(
                command.label(),
                command.clientId(),
                encClientSecret,
                encWebhookSecret,
                command.defaultBeneficiaryId(),
                clock.instant()
        );
        PluggyConnection saved = connectionRepository.save(created);
        apiKeyCache.put(saved.getId(), apiKey);
        return toView(saved);
    }

    public ConnectionView update(UUID id, UpdateConnectionCommand command) {
        ensureCipherConfigured();
        PluggyConnection existing = connectionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pluggy connection not found: " + id));

        UUID targetClientId = command.clientId() != null ? command.clientId() : existing.getClientId();
        if (!targetClientId.equals(existing.getClientId())
                && connectionRepository.findByClientId(targetClientId).isPresent()) {
            throw new ResourceConflictException("Já existe outra conexão cadastrada para este clientId.");
        }
        validateBeneficiaryIfPresent(command.defaultBeneficiaryId());

        boolean hasNewClientSecret = command.clientSecret() != null && !command.clientSecret().isBlank();
        boolean credentialsChanged = !targetClientId.equals(existing.getClientId()) || hasNewClientSecret;
        String newEncClientSecret = null;
        String newApiKey = null;

        if (credentialsChanged) {
            String effectiveSecret = hasNewClientSecret
                    ? command.clientSecret().trim()
                    : secretCipher.decrypt(existing.getEncryptedClientSecret());
            newApiKey = pluggyClient.authenticate(targetClientId, effectiveSecret);
            if (hasNewClientSecret) {
                newEncClientSecret = secretCipher.encrypt(effectiveSecret);
            }
        }

        String newEncWebhookSecret = null;
        if (!command.clearWebhookSecret() && command.webhookSecret() != null && !command.webhookSecret().isBlank()) {
            newEncWebhookSecret = secretCipher.encrypt(command.webhookSecret().trim());
        }

        existing.update(
                command.label(),
                targetClientId,
                newEncClientSecret,
                newEncWebhookSecret,
                command.clearWebhookSecret(),
                command.defaultBeneficiaryId(),
                clock.instant()
        );
        PluggyConnection saved = connectionRepository.save(existing);
        apiKeyCache.invalidate(saved.getId());
        if (newApiKey != null) {
            apiKeyCache.put(saved.getId(), newApiKey);
        }
        return toView(saved);
    }

    public void delete(UUID id) {
        if (connectionRepository.findById(id).isEmpty()) {
            throw new ResourceNotFoundException("Pluggy connection not found: " + id);
        }
        connectionRepository.deleteById(id);
        apiKeyCache.invalidate(id);
    }

    private void ensureCipherConfigured() {
        if (!secretCipher.isConfigured()) {
            throw new OpenFinanceUnavailableException(
                    "Open Finance não configurado: defina LUMO_OPEN_FINANCE_ENCRYPTION_KEY (mínimo 32 bytes)."
            );
        }
    }

    private void validateBeneficiaryIfPresent(UUID beneficiaryId) {
        if (beneficiaryId != null && beneficiaryRepository.findById(beneficiaryId).isEmpty()) {
            throw new ResourceNotFoundException("Beneficiary not found: " + beneficiaryId);
        }
    }

    private ConnectionView toView(PluggyConnection conn) {
        List<BankItemView> items = bankItemRepository.findByPluggyConnectionId(conn.getId()).stream()
                .map(this::toItemView)
                .toList();
        return new ConnectionView(
                conn.getId(),
                conn.getLabel(),
                conn.getClientId(),
                true,
                conn.hasWebhookSecret(),
                buildWebhookUrl(conn.getId()),
                conn.getDefaultBeneficiaryId(),
                conn.isActive(),
                conn.getCreatedAt(),
                conn.getUpdatedAt(),
                items
        );
    }

    private BankItemView toItemView(BankItem item) {
        return new BankItemView(
                item.getId(),
                item.getPluggyConnectionId(),
                item.getExternalItemId(),
                item.getConnectorId(),
                item.getConnectorName(),
                item.getExecutionStatus(),
                item.getExecutionStatus().needsReauthentication(),
                item.getLastSyncedAt(),
                item.getLastErrorMessage()
        );
    }

    private String buildWebhookUrl(UUID connectionId) {
        String path = "/api/v1/open-finance/webhooks/pluggy/" + connectionId;
        return settings.publicBaseUrl()
                .map(base -> base.endsWith("/") ? base.substring(0, base.length() - 1) + path : base + path)
                .orElse(path);
    }

    public record CreateConnectionCommand(
            String label,
            UUID clientId,
            String clientSecret,
            String webhookSecret,
            UUID defaultBeneficiaryId
    ) {
    }

    public record UpdateConnectionCommand(
            String label,
            UUID clientId,
            String clientSecret,
            String webhookSecret,
            boolean clearWebhookSecret,
            UUID defaultBeneficiaryId
    ) {
    }

    public record ConnectionsListView(
            boolean encryptionConfigured,
            List<ConnectionView> connections
    ) {
    }

    public record ConnectionView(
            UUID id,
            String label,
            UUID clientId,
            boolean hasClientSecret,
            boolean hasWebhookSecret,
            String webhookUrl,
            UUID defaultBeneficiaryId,
            boolean active,
            Instant createdAt,
            Instant updatedAt,
            List<BankItemView> items
    ) {
    }

    public record BankItemView(
            UUID id,
            UUID pluggyConnectionId,
            String externalItemId,
            Integer connectorId,
            String connectorName,
            BankItemExecutionStatus executionStatus,
            boolean needsReauthentication,
            Instant lastSyncedAt,
            String lastErrorMessage
    ) {
    }
}
