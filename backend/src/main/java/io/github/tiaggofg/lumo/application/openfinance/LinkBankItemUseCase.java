package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.inject.Inject;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

@Command
public class LinkBankItemUseCase {

    private final PluggyConnectionRepository connectionRepository;
    private final BankItemRepository bankItemRepository;
    private final PluggyClientPort pluggyClient;
    private final PluggyApiKeyCacheService apiKeyCache;
    private final SyncBankItemUseCase syncBankItemUseCase;
    private final Clock clock;

    @Inject
    public LinkBankItemUseCase(
            PluggyConnectionRepository connectionRepository,
            BankItemRepository bankItemRepository,
            PluggyClientPort pluggyClient,
            PluggyApiKeyCacheService apiKeyCache,
            SyncBankItemUseCase syncBankItemUseCase,
            Clock clock
    ) {
        this.connectionRepository = Objects.requireNonNull(connectionRepository);
        this.bankItemRepository = Objects.requireNonNull(bankItemRepository);
        this.pluggyClient = Objects.requireNonNull(pluggyClient);
        this.apiKeyCache = Objects.requireNonNull(apiKeyCache);
        this.syncBankItemUseCase = Objects.requireNonNull(syncBankItemUseCase);
        this.clock = Objects.requireNonNull(clock);
    }

    public LinkItemResult link(UUID connectionId, String rawExternalItemId) {
        String externalItemId = validateUuidItemId(rawExternalItemId);
        PluggyConnection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pluggy connection not found: " + connectionId));

        if (bankItemRepository.findByPluggyConnectionIdAndExternalItemId(connectionId, externalItemId).isPresent()) {
            throw new ResourceConflictException("Este itemId já está vinculado a esta conexão.");
        }

        PluggyClientPort.PluggyItemPayload remoteItem = apiKeyCache.executeWithApiKey(
                connection,
                apiKey -> pluggyClient.getItem(apiKey, externalItemId)
        );
        String rawStatus = remoteItem.executionStatus() != null ? remoteItem.executionStatus() : remoteItem.status();
        BankItem created = BankItem.create(
                connectionId,
                externalItemId,
                remoteItem.connectorId(),
                remoteItem.connectorName(),
                BankItemExecutionStatus.fromPluggy(rawStatus),
                clock.instant()
        );
        BankItem saved = bankItemRepository.save(created);
        SyncBankItemUseCase.SyncSummary syncSummary = syncBankItemUseCase.syncItem(saved.getId(), false);
        BankItem refreshed = bankItemRepository.findById(saved.getId()).orElse(saved);

        return new LinkItemResult(
                new ManagePluggyConnectionUseCase.BankItemView(
                        refreshed.getId(),
                        refreshed.getPluggyConnectionId(),
                        refreshed.getExternalItemId(),
                        refreshed.getConnectorId(),
                        refreshed.getConnectorName(),
                        refreshed.getExecutionStatus(),
                        refreshed.getExecutionStatus().needsReauthentication(),
                        refreshed.getLastSyncedAt(),
                        refreshed.getLastErrorMessage()
                ),
                syncSummary
        );
    }

    public void unlink(UUID bankItemId) {
        if (bankItemRepository.findById(bankItemId).isEmpty()) {
            throw new ResourceNotFoundException("Bank item not found: " + bankItemId);
        }
        bankItemRepository.deleteById(bankItemId);
    }

    private static String validateUuidItemId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainValidationException("itemId", "Pluggy itemId is required.");
        }
        String trimmed = raw.trim();
        try {
            UUID.fromString(trimmed);
            return trimmed;
        } catch (IllegalArgumentException ex) {
            throw new DomainValidationException("itemId", "Pluggy itemId must be a valid UUID.");
        }
    }

    public record LinkItemResult(
            ManagePluggyConnectionUseCase.BankItemView item,
            SyncBankItemUseCase.SyncSummary initialSync
    ) {
    }
}
