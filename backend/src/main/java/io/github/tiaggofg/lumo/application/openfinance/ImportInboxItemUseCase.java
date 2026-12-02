package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.budget.CreateMonthlyBudgetUseCase;
import io.github.tiaggofg.lumo.application.catalog.CatalogReferenceValidator;
import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.budget.MonthlyBudget;
import io.github.tiaggofg.lumo.domain.budget.MonthlyBudgetRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMappingRepository;
import io.github.tiaggofg.lumo.domain.shared.CompetenceMonth;
import io.github.tiaggofg.lumo.domain.shared.Money;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.Transaction;
import io.github.tiaggofg.lumo.domain.transaction.TransactionRepository;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Command
public class ImportInboxItemUseCase {

    private final BankTransactionRepository bankTransactionRepository;
    private final CreditCardBillRepository creditCardBillRepository;
    private final BankAccountRepository bankAccountRepository;
    private final PluggyCategoryMappingRepository categoryMappingRepository;
    private final MonthlyBudgetRepository monthlyBudgetRepository;
    private final CreateMonthlyBudgetUseCase createMonthlyBudgetUseCase;
    private final TransactionRepository transactionRepository;
    private final CatalogReferenceValidator catalogReferenceValidator;
    private final Clock clock;

    @Inject
    public ImportInboxItemUseCase(
            BankTransactionRepository bankTransactionRepository,
            CreditCardBillRepository creditCardBillRepository,
            BankAccountRepository bankAccountRepository,
            PluggyCategoryMappingRepository categoryMappingRepository,
            MonthlyBudgetRepository monthlyBudgetRepository,
            CreateMonthlyBudgetUseCase createMonthlyBudgetUseCase,
            TransactionRepository transactionRepository,
            CatalogReferenceValidator catalogReferenceValidator,
            Clock clock
    ) {
        this.bankTransactionRepository = Objects.requireNonNull(bankTransactionRepository);
        this.creditCardBillRepository = Objects.requireNonNull(creditCardBillRepository);
        this.bankAccountRepository = Objects.requireNonNull(bankAccountRepository);
        this.categoryMappingRepository = Objects.requireNonNull(categoryMappingRepository);
        this.monthlyBudgetRepository = Objects.requireNonNull(monthlyBudgetRepository);
        this.createMonthlyBudgetUseCase = Objects.requireNonNull(createMonthlyBudgetUseCase);
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
        this.catalogReferenceValidator = Objects.requireNonNull(catalogReferenceValidator);
        this.clock = Objects.requireNonNull(clock);
    }

    public ImportResult importSingle(InboxSourceType sourceType, UUID sourceId, ImportCommand command) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(ZoneOffset.UTC).toLocalDate();

        if (sourceType == InboxSourceType.BANK_TRANSACTION) {
            return importBankTransaction(sourceId, command, today, now);
        }
        return importCreditCardBill(sourceId, command, today, now);
    }

    private ImportResult importBankTransaction(UUID sourceId, ImportCommand cmd, LocalDate today, Instant now) {
        BankTransaction bankTx = bankTransactionRepository.findById(sourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank transaction not found: " + sourceId));
        BankAccount account = bankAccountRepository.findById(bankTx.getBankAccountId()).orElse(null);

        TransactionType type = cmd != null && cmd.type() != null ? cmd.type() : bankTx.toTransactionType();
        String description = cmd != null && cmd.description() != null && !cmd.description().isBlank()
                ? cmd.description()
                : bankTx.suggestedDescription();
        BigDecimal amount = cmd != null && cmd.amount() != null ? cmd.amount() : bankTx.getAmount();
        TransactionStatus status = cmd != null && cmd.status() != null ? cmd.status() : bankTx.targetTransactionStatus();
        LocalDate dueDate = cmd != null && cmd.dueDate() != null ? cmd.dueDate() : bankTx.getTransactionDate();
        LocalDate paymentDate = status == TransactionStatus.SETTLED
                ? (cmd != null && cmd.paymentDate() != null ? cmd.paymentDate() : bankTx.getTransactionDate())
                : null;
        String competenceMonth = cmd != null && cmd.competenceMonth() != null && !cmd.competenceMonth().isBlank()
                ? cmd.competenceMonth().trim()
                : toMonth(bankTx.getTransactionDate());

        UUID categoryId = cmd != null && cmd.categoryId() != null
                ? cmd.categoryId()
                : resolveMappedCategory(bankTx.getPluggyCategoryId());
        UUID beneficiaryId = cmd != null && cmd.beneficiaryId() != null
                ? cmd.beneficiaryId()
                : (account != null ? account.getDefaultBeneficiaryId() : null);
        UUID originId = type == TransactionType.INCOME && cmd != null ? cmd.originId() : null;
        String notes = cmd != null ? cmd.notes() : null;

        validateCatalogReferences(type, categoryId, beneficiaryId, originId);

        BudgetResolution budget = findOrCreateBudget(competenceMonth);
        Transaction createdTx = Transaction.createManual(
                budget.budgetId(),
                type,
                description,
                Money.positive(amount),
                status,
                dueDate,
                paymentDate,
                notes,
                categoryId,
                beneficiaryId,
                originId,
                today,
                now
        );

        // Validate inbox state transition BEFORE persisting budget transaction
        bankTx.markImported(createdTx.getId(), now);

        transactionRepository.save(createdTx);
        bankTransactionRepository.save(bankTx);

        return new ImportResult(
                InboxSourceType.BANK_TRANSACTION,
                bankTx.getId(),
                createdTx.getId(),
                budget.budgetId(),
                competenceMonth,
                budget.created()
        );
    }

    private ImportResult importCreditCardBill(UUID sourceId, ImportCommand cmd, LocalDate today, Instant now) {
        CreditCardBill bill = creditCardBillRepository.findById(sourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Credit card bill not found: " + sourceId));
        BankAccount account = bankAccountRepository.findById(bill.getBankAccountId()).orElse(null);

        TransactionType type = cmd != null && cmd.type() != null ? cmd.type() : TransactionType.EXPENSE;
        String defaultMonth = toMonth(bill.getDueDate());
        String defaultDesc = "Fatura " + (account != null ? account.displayName() : "Cartão") + " (" + defaultMonth + ")";
        String description = cmd != null && cmd.description() != null && !cmd.description().isBlank()
                ? cmd.description()
                : (defaultDesc.length() > 140 ? defaultDesc.substring(0, 140) : defaultDesc);
        BigDecimal amount = cmd != null && cmd.amount() != null ? cmd.amount() : bill.getTotalAmount();
        TransactionStatus status = cmd != null && cmd.status() != null ? cmd.status() : bill.targetTransactionStatus();
        LocalDate dueDate = cmd != null && cmd.dueDate() != null ? cmd.dueDate() : bill.getDueDate();
        LocalDate paymentDate = status == TransactionStatus.SETTLED
                ? (cmd != null && cmd.paymentDate() != null ? cmd.paymentDate() : bill.getDueDate())
                : null;
        String competenceMonth = cmd != null && cmd.competenceMonth() != null && !cmd.competenceMonth().isBlank()
                ? cmd.competenceMonth().trim()
                : defaultMonth;

        UUID categoryId = cmd != null && cmd.categoryId() != null
                ? cmd.categoryId()
                : resolveMappedCategory("05070000");
        UUID beneficiaryId = cmd != null && cmd.beneficiaryId() != null
                ? cmd.beneficiaryId()
                : (account != null ? account.getDefaultBeneficiaryId() : null);
        UUID originId = type == TransactionType.INCOME && cmd != null ? cmd.originId() : null;
        String notes = cmd != null ? cmd.notes() : null;

        validateCatalogReferences(type, categoryId, beneficiaryId, originId);

        BudgetResolution budget = findOrCreateBudget(competenceMonth);
        Transaction createdTx = Transaction.createManual(
                budget.budgetId(),
                type,
                description,
                Money.positive(amount),
                status,
                dueDate,
                paymentDate,
                notes,
                categoryId,
                beneficiaryId,
                originId,
                today,
                now
        );

        bill.markImported(createdTx.getId(), now);

        transactionRepository.save(createdTx);
        creditCardBillRepository.save(bill);

        return new ImportResult(
                InboxSourceType.CREDIT_CARD_BILL,
                bill.getId(),
                createdTx.getId(),
                budget.budgetId(),
                competenceMonth,
                budget.created()
        );
    }

    private UUID resolveMappedCategory(String pluggyCategoryId) {
        if (pluggyCategoryId == null || pluggyCategoryId.isBlank()) {
            return null;
        }
        return categoryMappingRepository.findByPluggyCategoryId(pluggyCategoryId)
                .map(PluggyCategoryMapping::lumoCategoryId)
                .orElse(null);
    }

    private void validateCatalogReferences(TransactionType type, UUID categoryId, UUID beneficiaryId, UUID originId) {
        catalogReferenceValidator.validateCategory(categoryId, type, null);
        catalogReferenceValidator.validateBeneficiary(beneficiaryId, null);
        catalogReferenceValidator.validateOrigin(originId, type, null);
    }

    private BudgetResolution findOrCreateBudget(String competenceMonthRaw) {
        CompetenceMonth cm = CompetenceMonth.parse(competenceMonthRaw);
        Optional<MonthlyBudget> existing = monthlyBudgetRepository.findByCompetenceMonthGreaterThanEqual(cm).stream()
                .filter(b -> b.getCompetenceMonth().equals(cm))
                .findFirst();
        if (existing.isPresent()) {
            return new BudgetResolution(existing.get().getId(), false);
        }
        var created = createMonthlyBudgetUseCase.execute(cm.toIsoString());
        return new BudgetResolution(created.id(), true);
    }

    private static String toMonth(LocalDate date) {
        return String.format("%04d-%02d", date.getYear(), date.getMonthValue());
    }

    private record BudgetResolution(UUID budgetId, boolean created) {
    }

    public record ImportCommand(
            String competenceMonth,
            TransactionType type,
            String description,
            BigDecimal amount,
            TransactionStatus status,
            LocalDate dueDate,
            LocalDate paymentDate,
            UUID categoryId,
            UUID beneficiaryId,
            UUID originId,
            String notes
    ) {
    }

    public record ImportResult(
            InboxSourceType sourceType,
            UUID sourceId,
            UUID transactionId,
            UUID monthlyBudgetId,
            String competenceMonth,
            boolean budgetCreated
    ) {
    }
}
