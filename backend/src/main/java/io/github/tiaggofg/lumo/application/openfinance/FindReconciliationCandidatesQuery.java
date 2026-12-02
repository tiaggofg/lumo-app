package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Query;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.openfinance.ReconciliationCandidateScorer;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import jakarta.inject.Inject;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Query
public class FindReconciliationCandidatesQuery {

    private final BankTransactionRepository bankTransactionRepository;
    private final CreditCardBillRepository creditCardBillRepository;
    private final OpenFinanceReadModelPort readModel;
    private final ReconciliationCandidateScorer scorer = new ReconciliationCandidateScorer();

    @Inject
    public FindReconciliationCandidatesQuery(
            BankTransactionRepository bankTransactionRepository,
            CreditCardBillRepository creditCardBillRepository,
            OpenFinanceReadModelPort readModel
    ) {
        this.bankTransactionRepository = Objects.requireNonNull(bankTransactionRepository);
        this.creditCardBillRepository = Objects.requireNonNull(creditCardBillRepository);
        this.readModel = Objects.requireNonNull(readModel);
    }

    public CandidatesResult execute(InboxSourceType sourceType, UUID sourceId, String competenceMonthOverride) {
        ReconciliationCandidateScorer.InboxItemSnapshot snapshot;
        String defaultMonth;

        if (sourceType == InboxSourceType.BANK_TRANSACTION) {
            BankTransaction tx = bankTransactionRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bank transaction not found: " + sourceId));
            snapshot = new ReconciliationCandidateScorer.InboxItemSnapshot(
                    tx.toTransactionType(),
                    tx.getAmount(),
                    tx.getTransactionDate(),
                    tx.suggestedDescription()
            );
            defaultMonth = toMonth(tx.getTransactionDate());
        } else {
            CreditCardBill bill = creditCardBillRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Credit card bill not found: " + sourceId));
            snapshot = new ReconciliationCandidateScorer.InboxItemSnapshot(
                    TransactionType.EXPENSE,
                    bill.getTotalAmount(),
                    bill.getDueDate(),
                    "Fatura cartão"
            );
            defaultMonth = toMonth(bill.getDueDate());
        }

        String targetMonth = (competenceMonthOverride != null && !competenceMonthOverride.isBlank())
                ? competenceMonthOverride.trim()
                : defaultMonth;

        List<ReconciliationCandidateScorer.BudgetTransactionCandidate> candidates =
                readModel.findBudgetTransactionCandidates(targetMonth);
        List<ReconciliationCandidateScorer.RankedCandidate> ranked = scorer.rank(snapshot, candidates);
        return new CandidatesResult(targetMonth, ranked);
    }

    private static String toMonth(LocalDate date) {
        return String.format("%04d-%02d", date.getYear(), date.getMonthValue());
    }

    public record CandidatesResult(
            String competenceMonth,
            List<ReconciliationCandidateScorer.RankedCandidate> candidates
    ) {
    }
}
