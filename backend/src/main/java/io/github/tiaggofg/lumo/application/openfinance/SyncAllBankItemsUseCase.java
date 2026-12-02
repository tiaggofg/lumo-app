package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@ApplicationScoped
public class SyncAllBankItemsUseCase {

    private final BankItemRepository bankItemRepository;
    private final SyncBankItemUseCase syncBankItemUseCase;

    @Inject
    public SyncAllBankItemsUseCase(
            BankItemRepository bankItemRepository,
            SyncBankItemUseCase syncBankItemUseCase
    ) {
        this.bankItemRepository = Objects.requireNonNull(bankItemRepository);
        this.syncBankItemUseCase = Objects.requireNonNull(syncBankItemUseCase);
    }

    public SyncAllResult execute(boolean allowRemoteRefresh) {
        List<BankItem> items = bankItemRepository.findAllActive();
        List<ItemSyncOutcome> outcomes = new ArrayList<>();
        int succeeded = 0;
        int failed = 0;

        for (BankItem item : items) {
            try {
                SyncBankItemUseCase.SyncSummary summary = syncBankItemUseCase.syncItem(item.getId(), allowRemoteRefresh);
                outcomes.add(new ItemSyncOutcome(item.getId(), item.getConnectorName(), true, summary, null));
                succeeded++;
            } catch (Exception ex) {
                String message = ex.getMessage() != null ? ex.getMessage() : "Falha na sincronização";
                syncBankItemUseCase.recordSyncFailure(item.getId(), BankItemExecutionStatus.ERROR, message);
                outcomes.add(new ItemSyncOutcome(item.getId(), item.getConnectorName(), false, null, message));
                failed++;
            }
        }
        return new SyncAllResult(items.size(), succeeded, failed, outcomes);
    }

    public record SyncAllResult(
            int totalItems,
            int succeededCount,
            int failedCount,
            List<ItemSyncOutcome> outcomes
    ) {
    }

    public record ItemSyncOutcome(
            UUID bankItemId,
            String connectorName,
            boolean success,
            SyncBankItemUseCase.SyncSummary summary,
            String errorMessage
    ) {
    }
}
