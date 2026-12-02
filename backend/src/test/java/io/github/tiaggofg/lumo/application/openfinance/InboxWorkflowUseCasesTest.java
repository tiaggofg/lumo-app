package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.budget.BudgetReadModelPort;
import io.github.tiaggofg.lumo.application.budget.CreateMonthlyBudgetUseCase;
import io.github.tiaggofg.lumo.application.catalog.CatalogReferenceValidator;
import io.github.tiaggofg.lumo.domain.budget.MonthlyBudget;
import io.github.tiaggofg.lumo.domain.budget.MonthlyBudgetRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountSubtype;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionDirection;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMappingRepository;
import io.github.tiaggofg.lumo.domain.openfinance.ReconciliationCandidateScorer;
import io.github.tiaggofg.lumo.domain.shared.CompetenceMonth;
import io.github.tiaggofg.lumo.domain.shared.Money;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.Transaction;
import io.github.tiaggofg.lumo.domain.transaction.TransactionRepository;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InboxWorkflowUseCasesTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 10);
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private BankTransactionRepository bankTransactionRepository;
    private CreditCardBillRepository creditCardBillRepository;
    private BankAccountRepository bankAccountRepository;
    private PluggyCategoryMappingRepository categoryMappingRepository;
    private MonthlyBudgetRepository monthlyBudgetRepository;
    private CreateMonthlyBudgetUseCase createMonthlyBudgetUseCase;
    private TransactionRepository transactionRepository;
    private CatalogReferenceValidator catalogReferenceValidator;
    private OpenFinanceReadModelPort readModel;

    private ImportInboxItemUseCase importUseCase;
    private ReconcileInboxItemUseCase reconcileUseCase;
    private IgnoreAndRestoreInboxItemUseCase ignoreRestoreUseCase;
    private BatchOpenFinanceInboxUseCase batchUseCase;
    private FindReconciliationCandidatesQuery candidatesQuery;

    @BeforeEach
    void setUp() {
        bankTransactionRepository = mock(BankTransactionRepository.class);
        creditCardBillRepository = mock(CreditCardBillRepository.class);
        bankAccountRepository = mock(BankAccountRepository.class);
        categoryMappingRepository = mock(PluggyCategoryMappingRepository.class);
        monthlyBudgetRepository = mock(MonthlyBudgetRepository.class);
        createMonthlyBudgetUseCase = mock(CreateMonthlyBudgetUseCase.class);
        transactionRepository = mock(TransactionRepository.class);
        catalogReferenceValidator = mock(CatalogReferenceValidator.class);
        readModel = mock(OpenFinanceReadModelPort.class);

        when(bankTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(creditCardBillRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        importUseCase = new ImportInboxItemUseCase(
                bankTransactionRepository, creditCardBillRepository, bankAccountRepository,
                categoryMappingRepository, monthlyBudgetRepository, createMonthlyBudgetUseCase,
                transactionRepository, catalogReferenceValidator, CLOCK
        );
        reconcileUseCase = new ReconcileInboxItemUseCase(
                bankTransactionRepository, creditCardBillRepository, transactionRepository, CLOCK
        );
        ignoreRestoreUseCase = new IgnoreAndRestoreInboxItemUseCase(
                bankTransactionRepository, creditCardBillRepository, bankAccountRepository, CLOCK
        );
        batchUseCase = new BatchOpenFinanceInboxUseCase(importUseCase, ignoreRestoreUseCase);
        candidatesQuery = new FindReconciliationCandidatesQuery(
                bankTransactionRepository, creditCardBillRepository, readModel
        );
    }

    @Test
    void shouldImportBankTransactionCreatingMonthlyBudgetWhenAbsent() {
        BankAccount acc = bankAccount(BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT);
        BankTransaction tx = bankTx(acc.getId(), BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED, "120.00");
        UUID createdBudgetId = UUID.randomUUID();

        when(bankTransactionRepository.findById(tx.getId())).thenReturn(Optional.of(tx));
        when(bankAccountRepository.findById(acc.getId())).thenReturn(Optional.of(acc));
        when(monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(CompetenceMonth.parse("2026-12"))).thenReturn(List.of());
        when(createMonthlyBudgetUseCase.execute("2026-12")).thenReturn(
                new BudgetReadModelPort.CreateMonthlyBudgetOutput(createdBudgetId, "2026-12", 2, BudgetReadModelPort.BudgetSummaryOutput.zero(), NOW, NOW)
        );

        var result = importUseCase.importSingle(InboxSourceType.BANK_TRANSACTION, tx.getId(), null);

        assertThat(result.budgetCreated()).isTrue();
        assertThat(result.monthlyBudgetId()).isEqualTo(createdBudgetId);
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        assertThat(tx.getLinkedTransactionId()).isEqualTo(result.transactionId());

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TransactionStatus.SETTLED);
        assertThat(captor.getValue().getPaymentDate()).isEqualTo(DATE);
    }

    @Test
    void shouldImportPendingBankTransactionAsPendingWithoutPaymentDate() {
        BankAccount acc = bankAccount(BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT);
        BankTransaction tx = bankTx(acc.getId(), BankTransactionDirection.DEBIT, BankTransactionStatus.PENDING, "80.00");
        MonthlyBudget budget = MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW);

        when(bankTransactionRepository.findById(tx.getId())).thenReturn(Optional.of(tx));
        when(bankAccountRepository.findById(acc.getId())).thenReturn(Optional.of(acc));
        when(monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(CompetenceMonth.parse("2026-12"))).thenReturn(List.of(budget));

        importUseCase.importSingle(InboxSourceType.BANK_TRANSACTION, tx.getId(), null);

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TransactionStatus.PENDING);
        assertThat(captor.getValue().getPaymentDate()).isNull();
    }

    @Test
    void shouldImportOpenCreditCardBillAsEstimatedAndUseMappedCategory() {
        BankAccount card = bankAccount(BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD);
        CreditCardBill bill = CreditCardBill.create(card.getId(), "OPEN:2026-12-10", CreditCardBillStatus.OPEN, DATE, DATE.minusDays(7), new BigDecimal("1400.00"), true, NOW);
        MonthlyBudget budget = MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW);
        UUID cardCatId = UUID.randomUUID();

        when(creditCardBillRepository.findById(bill.getId())).thenReturn(Optional.of(bill));
        when(bankAccountRepository.findById(card.getId())).thenReturn(Optional.of(card));
        when(categoryMappingRepository.findByPluggyCategoryId("05070000"))
                .thenReturn(Optional.of(new PluggyCategoryMapping("05070000", cardCatId, NOW)));
        when(monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(CompetenceMonth.parse("2026-12"))).thenReturn(List.of(budget));

        var result = importUseCase.importSingle(InboxSourceType.CREDIT_CARD_BILL, bill.getId(), null);

        assertThat(result.budgetCreated()).isFalse();
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TransactionStatus.ESTIMATED);
        assertThat(captor.getValue().getCategoryId()).isEqualTo(cardCatId);
    }

    @Test
    void shouldImportPaidCreditCardBillAsSettled() {
        BankAccount card = bankAccount(BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD);
        CreditCardBill bill = CreditCardBill.create(card.getId(), "bill-1", CreditCardBillStatus.PAID, DATE, DATE.minusDays(7), new BigDecimal("600.00"), true, NOW);
        MonthlyBudget budget = MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW);

        when(creditCardBillRepository.findById(bill.getId())).thenReturn(Optional.of(bill));
        when(bankAccountRepository.findById(card.getId())).thenReturn(Optional.of(card));
        when(monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(CompetenceMonth.parse("2026-12"))).thenReturn(List.of(budget));

        importUseCase.importSingle(InboxSourceType.CREDIT_CARD_BILL, bill.getId(), null);

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(TransactionStatus.SETTLED);
        assertThat(captor.getValue().getPaymentDate()).isEqualTo(DATE);
    }

    @Test
    void shouldPreserveOriginIdOnlyForIncomeImports() {
        BankAccount acc = bankAccount(BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT);
        BankTransaction tx = bankTx(acc.getId(), BankTransactionDirection.CREDIT, BankTransactionStatus.POSTED, "300.00");
        MonthlyBudget budget = MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW);
        UUID originId = UUID.randomUUID();

        when(bankTransactionRepository.findById(tx.getId())).thenReturn(Optional.of(tx));
        when(bankAccountRepository.findById(acc.getId())).thenReturn(Optional.of(acc));
        when(monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(CompetenceMonth.parse("2026-12"))).thenReturn(List.of(budget));

        importUseCase.importSingle(InboxSourceType.BANK_TRANSACTION, tx.getId(), new ImportInboxItemUseCase.ImportCommand(
                "2026-12", TransactionType.INCOME, "Rateio Netflix", new BigDecimal("300.00"),
                TransactionStatus.SETTLED, DATE, DATE, null, null, originId, "nota"
        ));

        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getOriginId()).isEqualTo(originId);
    }

    @Test
    void shouldRejectReimportingAlreadyImportedItemWith409() {
        BankAccount acc = bankAccount(BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT);
        BankTransaction tx = bankTx(acc.getId(), BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED, "50.00");
        tx.markImported(UUID.randomUUID(), NOW);
        MonthlyBudget budget = MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW);

        when(bankTransactionRepository.findById(tx.getId())).thenReturn(Optional.of(tx));
        when(bankAccountRepository.findById(acc.getId())).thenReturn(Optional.of(acc));
        when(monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(CompetenceMonth.parse("2026-12"))).thenReturn(List.of(budget));

        assertThatThrownBy(() -> importUseCase.importSingle(InboxSourceType.BANK_TRANSACTION, tx.getId(), null))
                .isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void shouldReconcileBankTransactionUpdatingExistingEstimatedTransactionToSettled() {
        BankTransaction bankTx = bankTx(UUID.randomUUID(), BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED, "215.40");
        Transaction existing = Transaction.createManual(
                UUID.randomUUID(), TransactionType.EXPENSE, "Luz", Money.positive(new BigDecimal("200.00")),
                TransactionStatus.ESTIMATED, DATE, null, null, null, null, DATE, NOW
        );
        when(bankTransactionRepository.findById(bankTx.getId())).thenReturn(Optional.of(bankTx));
        when(transactionRepository.findById(existing.getId())).thenReturn(Optional.of(existing));

        var result = reconcileUseCase.execute(InboxSourceType.BANK_TRANSACTION, bankTx.getId(), existing.getId());

        assertThat(result.updatedAmount()).isEqualByComparingTo("215.40");
        assertThat(result.updatedStatus()).isEqualTo(TransactionStatus.SETTLED);
        assertThat(result.paymentDate()).isEqualTo(DATE);
        assertThat(bankTx.getInboxStatus()).isEqualTo(InboxStatus.RECONCILED);
        assertThat(bankTx.getLinkedTransactionId()).isEqualTo(existing.getId());
    }

    @Test
    void shouldReconcileOpenCreditCardBillKeepingStatusEstimated() {
        CreditCardBill openBill = CreditCardBill.create(UUID.randomUUID(), "OPEN:2026-12-10", CreditCardBillStatus.OPEN, DATE, null, new BigDecimal("1800.00"), true, NOW);
        Transaction existing = Transaction.createManual(
                UUID.randomUUID(), TransactionType.EXPENSE, "Fatura", Money.positive(new BigDecimal("1500.00")),
                TransactionStatus.ESTIMATED, DATE, null, null, null, null, DATE, NOW
        );
        when(creditCardBillRepository.findById(openBill.getId())).thenReturn(Optional.of(openBill));
        when(transactionRepository.findById(existing.getId())).thenReturn(Optional.of(existing));

        var result = reconcileUseCase.execute(InboxSourceType.CREDIT_CARD_BILL, openBill.getId(), existing.getId());

        assertThat(result.updatedAmount()).isEqualByComparingTo("1800.00");
        assertThat(result.updatedStatus()).isEqualTo(TransactionStatus.ESTIMATED);
        assertThat(openBill.getInboxStatus()).isEqualTo(InboxStatus.RECONCILED);
    }

    @Test
    void shouldIgnoreAndRestoreBankTransactionAndBill() {
        BankAccount acc = bankAccount(BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT);
        BankTransaction tx = bankTx(acc.getId(), BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED, "50.00");
        when(bankTransactionRepository.findById(tx.getId())).thenReturn(Optional.of(tx));
        when(bankAccountRepository.findById(acc.getId())).thenReturn(Optional.of(acc));

        ignoreRestoreUseCase.ignore(InboxSourceType.BANK_TRANSACTION, tx.getId());
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.IGNORED);

        ignoreRestoreUseCase.restore(InboxSourceType.BANK_TRANSACTION, tx.getId());
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
    }

    @Test
    void shouldIgnoreAndRestoreCreditCardBill() {
        BankAccount card = bankAccount(BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD);
        CreditCardBill bill = CreditCardBill.create(card.getId(), "b1", CreditCardBillStatus.CLOSED, DATE, null, new BigDecimal("300.00"), true, NOW);
        when(creditCardBillRepository.findById(bill.getId())).thenReturn(Optional.of(bill));
        when(bankAccountRepository.findById(card.getId())).thenReturn(Optional.of(card));

        ignoreRestoreUseCase.ignore(InboxSourceType.CREDIT_CARD_BILL, bill.getId());
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.IGNORED);

        ignoreRestoreUseCase.restore(InboxSourceType.CREDIT_CARD_BILL, bill.getId());
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
    }

    @Test
    void shouldIsolateErrorsInBatchImportAndBatchIgnore() {
        BankAccount acc = bankAccount(BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT);
        BankTransaction validTx = bankTx(acc.getId(), BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED, "50.00");
        UUID missingId = UUID.randomUUID();
        MonthlyBudget budget = MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW);

        when(bankTransactionRepository.findById(validTx.getId())).thenReturn(Optional.of(validTx));
        when(bankTransactionRepository.findById(missingId)).thenReturn(Optional.empty());
        when(bankAccountRepository.findById(acc.getId())).thenReturn(Optional.of(acc));
        when(monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(CompetenceMonth.parse("2026-12"))).thenReturn(List.of(budget));

        var importRes = batchUseCase.importBatch(List.of(
                new BatchOpenFinanceInboxUseCase.BatchItemRef(InboxSourceType.BANK_TRANSACTION, validTx.getId()),
                new BatchOpenFinanceInboxUseCase.BatchItemRef(InboxSourceType.BANK_TRANSACTION, missingId)
        ));
        assertThat(importRes.succeededCount()).isEqualTo(1);
        assertThat(importRes.failedCount()).isEqualTo(1);

        var ignoreRes = batchUseCase.ignoreBatch(List.of(
                new BatchOpenFinanceInboxUseCase.BatchItemRef(InboxSourceType.BANK_TRANSACTION, validTx.getId()), // already imported -> 409
                new BatchOpenFinanceInboxUseCase.BatchItemRef(InboxSourceType.BANK_TRANSACTION, missingId)
        ));
        assertThat(ignoreRes.succeededCount()).isEqualTo(0);
        assertThat(ignoreRes.failedCount()).isEqualTo(2);
    }

    @Test
    void shouldFindAndRankReconciliationCandidatesForBankTxAndBill() {
        BankTransaction tx = bankTx(UUID.randomUUID(), BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED, "100.00");
        when(bankTransactionRepository.findById(tx.getId())).thenReturn(Optional.of(tx));
        when(readModel.findBudgetTransactionCandidates("2026-12")).thenReturn(List.of(
                new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                        UUID.randomUUID(), UUID.randomUUID(), TransactionType.EXPENSE, "Internet",
                        new BigDecimal("100.00"), TransactionStatus.PENDING, DATE, null, null, true
                )
        ));

        var res = candidatesQuery.execute(InboxSourceType.BANK_TRANSACTION, tx.getId(), null);
        assertThat(res.competenceMonth()).isEqualTo("2026-12");
        assertThat(res.candidates()).hasSize(1);
    }

    @Test
    void shouldThrow404WhenReconcilingWithMissingTransactionOrItem() {
        UUID missing = UUID.randomUUID();
        when(transactionRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> reconcileUseCase.execute(InboxSourceType.BANK_TRANSACTION, UUID.randomUUID(), missing))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldDelegateListInboxQueryToReadModel() {
        ListInboxItemsQuery query = new ListInboxItemsQuery(readModel);
        var filter = new OpenFinanceReadModelPort.InboxFilter(InboxStatus.PENDING_REVIEW, null, null, null, null);
        query.execute(filter);
        verify(readModel).listInboxItems(filter);
    }

    @Test
    void shouldAllowOverridingCompetenceMonthWhenFindingCandidates() {
        CreditCardBill bill = CreditCardBill.create(UUID.randomUUID(), "b1", CreditCardBillStatus.OPEN, DATE, null, new BigDecimal("500.00"), true, NOW);
        when(creditCardBillRepository.findById(bill.getId())).thenReturn(Optional.of(bill));
        when(readModel.findBudgetTransactionCandidates("2027-01")).thenReturn(List.of());

        var res = candidatesQuery.execute(InboxSourceType.CREDIT_CARD_BILL, bill.getId(), "2027-01");
        assertThat(res.competenceMonth()).isEqualTo("2027-01");
    }

    @Test
    void shouldThrow404WhenImportingMissingBill() {
        UUID missing = UUID.randomUUID();
        when(creditCardBillRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> importUseCase.importSingle(InboxSourceType.CREDIT_CARD_BILL, missing, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private BankAccount bankAccount(BankAccountType type, BankAccountSubtype subtype) {
        return BankAccount.create(
                UUID.randomUUID(), "ext-acc", type, subtype, "Conta", "0001", "BRL",
                BigDecimal.TEN, null, null, null, null, null, NOW
        );
    }

    private BankTransaction bankTx(UUID accountId, BankTransactionDirection dir, BankTransactionStatus status, String amount) {
        return BankTransaction.create(
                accountId, null, UUID.randomUUID().toString(), dir, status, DATE,
                "Supermercado", null, new BigDecimal(amount), null, null, null, null, false, true, NOW
        );
    }
}
