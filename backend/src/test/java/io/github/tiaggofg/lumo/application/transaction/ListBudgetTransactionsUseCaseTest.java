package io.github.tiaggofg.lumo.application.transaction;

import io.github.tiaggofg.lumo.domain.budget.MonthlyBudget;
import io.github.tiaggofg.lumo.domain.budget.MonthlyBudgetRepository;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ListBudgetTransactionsUseCaseTest {

    private MonthlyBudgetRepository budgetRepository;
    private TransactionQueryPort transactionQueryPort;
    private ListBudgetTransactionsUseCase useCase;

    @BeforeEach
    void setUp() {
        budgetRepository = mock(MonthlyBudgetRepository.class);
        transactionQueryPort = mock(TransactionQueryPort.class);
        useCase = new ListBudgetTransactionsUseCase(budgetRepository, transactionQueryPort);
    }

    @Test
    void executeGroupedShouldPartitionIncomesAndExpensesPreservingOrder() {
        UUID budgetId = UUID.randomUUID();
        when(budgetRepository.findById(budgetId)).thenReturn(Optional.of(mock(MonthlyBudget.class)));

        var inc1 = output(budgetId, TransactionType.INCOME, "Salário", new BigDecimal("6500.00"));
        var exp1 = output(budgetId, TransactionType.EXPENSE, "Aluguel", new BigDecimal("1800.00"));
        var inc2 = output(budgetId, TransactionType.INCOME, "Freelance", new BigDecimal("1000.00"));
        var exp2 = output(budgetId, TransactionType.EXPENSE, "Internet", new BigDecimal("150.00"));

        when(transactionQueryPort.findByBudgetWithFilters(budgetId, null, null, null, null, null, null))
                .thenReturn(List.of(inc1, exp1, inc2, exp2));

        var result = useCase.executeGrouped(budgetId, null, null, null, null, null, null);

        assertThat(result.incomes()).containsExactly(inc1, inc2);
        assertThat(result.expenses()).containsExactly(exp1, exp2);
    }

    @Test
    void executeGroupedShouldReturnEmptyExpensesWhenFilteringByIncome() {
        UUID budgetId = UUID.randomUUID();
        when(budgetRepository.findById(budgetId)).thenReturn(Optional.of(mock(MonthlyBudget.class)));

        var inc = output(budgetId, TransactionType.INCOME, "Salário", new BigDecimal("6500.00"));
        when(transactionQueryPort.findByBudgetWithFilters(budgetId, TransactionType.INCOME, null, null, null, null, null))
                .thenReturn(List.of(inc));

        var result = useCase.executeGrouped(budgetId, TransactionType.INCOME, null, null, null, null, null);

        assertThat(result.incomes()).containsExactly(inc);
        assertThat(result.expenses()).isEmpty();
    }

    @Test
    void executeGroupedShouldReturnEmptyIncomesWhenFilteringByExpense() {
        UUID budgetId = UUID.randomUUID();
        when(budgetRepository.findById(budgetId)).thenReturn(Optional.of(mock(MonthlyBudget.class)));

        var exp = output(budgetId, TransactionType.EXPENSE, "Aluguel", new BigDecimal("1800.00"));
        when(transactionQueryPort.findByBudgetWithFilters(budgetId, TransactionType.EXPENSE, null, null, null, null, null))
                .thenReturn(List.of(exp));

        var result = useCase.executeGrouped(budgetId, TransactionType.EXPENSE, null, null, null, null, null);

        assertThat(result.incomes()).isEmpty();
        assertThat(result.expenses()).containsExactly(exp);
    }

    @Test
    void executeGroupedShouldReturnEmptyListsWhenQueryReturnsNothing() {
        UUID budgetId = UUID.randomUUID();
        when(budgetRepository.findById(budgetId)).thenReturn(Optional.of(mock(MonthlyBudget.class)));
        when(transactionQueryPort.findByBudgetWithFilters(budgetId, null, TransactionStatus.SETTLED, null, null, null, "xyz"))
                .thenReturn(List.of());

        var result = useCase.executeGrouped(budgetId, null, TransactionStatus.SETTLED, null, null, null, "xyz");

        assertThat(result.incomes()).isEmpty();
        assertThat(result.expenses()).isEmpty();
    }

    @Test
    void executeGroupedShouldThrowNotFoundWhenBudgetDoesNotExist() {
        UUID missingBudgetId = UUID.randomUUID();
        when(budgetRepository.findById(missingBudgetId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.executeGrouped(missingBudgetId, null, null, null, null, null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(missingBudgetId.toString());
        verifyNoInteractions(transactionQueryPort);
    }

    private static TransactionQueryPort.TransactionOutput output(
            UUID budgetId,
            TransactionType type,
            String description,
            BigDecimal amount
    ) {
        return new TransactionQueryPort.TransactionOutput(
                UUID.randomUUID(),
                budgetId,
                type,
                description,
                amount,
                TransactionStatus.PENDING,
                LocalDate.of(2027, 3, 10),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Instant.parse("2027-03-01T10:00:00Z"),
                Instant.parse("2027-03-01T10:00:00Z")
        );
    }
}
