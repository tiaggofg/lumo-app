package io.github.tiaggofg.lumo.application.transaction;

import io.github.tiaggofg.lumo.application.recurrence.RecurringOccurrenceExclusionPort;
import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.Transaction;
import io.github.tiaggofg.lumo.domain.transaction.TransactionRepository;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Command
public class DeleteTransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final RecurringOccurrenceExclusionPort exclusionPort;
    private final OpenFinanceUnlinkPort openFinanceUnlinkPort;
    private final Clock clock;

    public DeleteTransactionUseCase(
            TransactionRepository transactionRepository,
            RecurringOccurrenceExclusionPort exclusionPort,
            Clock clock
    ) {
        this(transactionRepository, exclusionPort, (txId, now) -> { }, clock);
    }

    @Inject
    public DeleteTransactionUseCase(
            TransactionRepository transactionRepository,
            RecurringOccurrenceExclusionPort exclusionPort,
            OpenFinanceUnlinkPort openFinanceUnlinkPort,
            Clock clock
    ) {
        this.transactionRepository = transactionRepository;
        this.exclusionPort = exclusionPort;
        this.openFinanceUnlinkPort = openFinanceUnlinkPort;
        this.clock = clock;
    }

    public void execute(UUID id) {
        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));

        Instant now = clock.instant();
        if (transaction.getSourceRecurringTransactionId() != null) {
            exclusionPort.recordExclusion(
                    transaction.getMonthlyBudgetId(),
                    transaction.getSourceRecurringTransactionId(),
                    now
            );
        }
        openFinanceUnlinkPort.unlinkTransaction(id, now);
        transactionRepository.deleteById(id);
    }
}
