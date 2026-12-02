package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@ApplicationScoped
public class BatchOpenFinanceInboxUseCase {

    private final ImportInboxItemUseCase importInboxItemUseCase;
    private final IgnoreAndRestoreInboxItemUseCase ignoreAndRestoreInboxItemUseCase;

    @Inject
    public BatchOpenFinanceInboxUseCase(
            ImportInboxItemUseCase importInboxItemUseCase,
            IgnoreAndRestoreInboxItemUseCase ignoreAndRestoreInboxItemUseCase
    ) {
        this.importInboxItemUseCase = Objects.requireNonNull(importInboxItemUseCase);
        this.ignoreAndRestoreInboxItemUseCase = Objects.requireNonNull(ignoreAndRestoreInboxItemUseCase);
    }

    public BatchResult importBatch(List<BatchItemRef> items) {
        int succeeded = 0;
        List<BatchItemError> errors = new ArrayList<>();
        for (BatchItemRef ref : items) {
            try {
                importInboxItemUseCase.importSingle(ref.sourceType(), ref.id(), null);
                succeeded++;
            } catch (Exception ex) {
                errors.add(new BatchItemError(ref.sourceType(), ref.id(), ex.getMessage() != null ? ex.getMessage() : "Erro ao importar"));
            }
        }
        return new BatchResult(items.size(), succeeded, errors.size(), errors);
    }

    public BatchResult ignoreBatch(List<BatchItemRef> items) {
        int succeeded = 0;
        List<BatchItemError> errors = new ArrayList<>();
        for (BatchItemRef ref : items) {
            try {
                ignoreAndRestoreInboxItemUseCase.ignore(ref.sourceType(), ref.id());
                succeeded++;
            } catch (Exception ex) {
                errors.add(new BatchItemError(ref.sourceType(), ref.id(), ex.getMessage() != null ? ex.getMessage() : "Erro ao ignorar"));
            }
        }
        return new BatchResult(items.size(), succeeded, errors.size(), errors);
    }

    public record BatchItemRef(InboxSourceType sourceType, UUID id) {
    }

    public record BatchItemError(InboxSourceType sourceType, UUID id, String message) {
    }

    public record BatchResult(
            int totalRequested,
            int succeededCount,
            int failedCount,
            List<BatchItemError> errors
    ) {
    }
}
