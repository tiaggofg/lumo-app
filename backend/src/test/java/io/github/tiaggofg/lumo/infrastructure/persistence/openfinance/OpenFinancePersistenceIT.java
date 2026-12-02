package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.application.transaction.DeleteTransactionUseCase;
import io.github.tiaggofg.lumo.domain.budget.MonthlyBudget;
import io.github.tiaggofg.lumo.domain.budget.MonthlyBudgetRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountSubtype;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionDirection;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategory;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMappingRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEvent;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEventRepository;
import io.github.tiaggofg.lumo.domain.shared.CompetenceMonth;
import io.github.tiaggofg.lumo.domain.shared.Money;
import io.github.tiaggofg.lumo.domain.transaction.Transaction;
import io.github.tiaggofg.lumo.domain.transaction.TransactionRepository;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class OpenFinancePersistenceIT {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    @Inject EntityManager entityManager;
    @Inject PluggyConnectionRepository connectionRepository;
    @Inject BankItemRepository bankItemRepository;
    @Inject BankAccountRepository bankAccountRepository;
    @Inject CreditCardBillRepository creditCardBillRepository;
    @Inject BankTransactionRepository bankTransactionRepository;
    @Inject PluggyCategoryRepository pluggyCategoryRepository;
    @Inject PluggyCategoryMappingRepository pluggyCategoryMappingRepository;
    @Inject PluggyWebhookEventRepository webhookEventRepository;
    @Inject MonthlyBudgetRepository monthlyBudgetRepository;
    @Inject TransactionRepository transactionRepository;
    @Inject DeleteTransactionUseCase deleteTransactionUseCase;

    @BeforeEach
    @Transactional
    void cleanDatabase() {
        entityManager.createNativeQuery("DELETE FROM pluggy_webhook_events").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM credit_card_bills").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_accounts").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_items").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM pluggy_connections").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM monthly_budgets").executeUpdate();
    }

    @Test
    @Transactional
    void shouldPersistAndFindConnectionAndBankItem() {
        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Meu Pluggy", UUID.randomUUID(), "v1:enc", "v1:wh", null, NOW)
        );
        BankItem item = bankItemRepository.save(
                BankItem.create(conn.getId(), "ext-item-1", 201, "Nubank", BankItemExecutionStatus.UPDATED, NOW)
        );

        assertThat(connectionRepository.findByClientId(conn.getClientId())).isPresent();
        assertThat(bankItemRepository.findByPluggyConnectionIdAndExternalItemId(conn.getId(), "ext-item-1"))
                .isPresent()
                .get()
                .extracting(BankItem::getId)
                .isEqualTo(item.getId());
    }

    @Test
    @Transactional
    void shouldUpsertBankAccountAndTransactionsIdempotently() {
        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc", null, null, NOW)
        );
        BankItem item = bankItemRepository.save(
                BankItem.create(conn.getId(), "ext-item-2", 201, "Itaú", BankItemExecutionStatus.UPDATED, NOW)
        );
        BankAccount account = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-acc-1", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Conta Corrente", "0001", "BRL", new BigDecimal("1000.00"), null, null, null, null, null, NOW
        ));
        BankTransaction tx = bankTransactionRepository.save(BankTransaction.create(
                account.getId(), null, "ext-tx-1", BankTransactionDirection.DEBIT, BankTransactionStatus.PENDING,
                LocalDate.of(2026, 12, 1), "Padaria", null, new BigDecimal("20.00"), null, null, null, null, false, true, NOW
        ));

        tx.updateFromSync(null, BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 1), "Padaria Central", "Padaria", new BigDecimal("22.50"),
                "10010000", "Supermercados", null, null, false, true, NOW.plusSeconds(10));
        bankTransactionRepository.save(tx);

        List<BankTransaction> stored = bankTransactionRepository.findByBankAccountId(account.getId());
        assertThat(stored).hasSize(1);
        assertThat(stored.getFirst().getAmount()).isEqualByComparingTo("22.50");
        assertThat(stored.getFirst().getBankStatus()).isEqualTo(BankTransactionStatus.POSTED);
    }

    @Test
    @Transactional
    void shouldPersistAndFindSyntheticOpenCreditCardBills() {
        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc", null, null, NOW)
        );
        BankItem item = bankItemRepository.save(
                BankItem.create(conn.getId(), "ext-item-3", 201, "Nubank", BankItemExecutionStatus.UPDATED, NOW)
        );
        BankAccount card = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-cc-1", BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD,
                "Cartão UV", "4321", "BRL", new BigDecimal("850.00"), new BigDecimal("10000.00"),
                new BigDecimal("9150.00"), LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12), null, NOW
        ));
        CreditCardBill openBill = creditCardBillRepository.save(CreditCardBill.create(
                card.getId(), CreditCardBill.syntheticOpenExternalId(LocalDate.of(2026, 12, 12)),
                CreditCardBillStatus.OPEN, LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 5),
                new BigDecimal("850.00"), true, NOW
        ));

        assertThat(creditCardBillRepository.findSyntheticOpenBillsByBankAccountId(card.getId()))
                .hasSize(1)
                .first()
                .extracting(CreditCardBill::getId)
                .isEqualTo(openBill.getId());
    }

    @Test
    @Transactional
    void shouldDeduplicateWebhookEventsByConnectionAndEventId() {
        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc", "v1:wh", null, NOW)
        );
        webhookEventRepository.save(PluggyWebhookEvent.create(conn.getId(), "evt-123", "item/updated", "item-1", NOW));

        assertThat(webhookEventRepository.existsByConnectionIdAndEventId(conn.getId(), "evt-123")).isTrue();
        assertThat(webhookEventRepository.existsByConnectionIdAndEventId(conn.getId(), "evt-999")).isFalse();
    }

    @Test
    @Transactional
    void shouldSaveAndDeletePluggyCategoriesAndMappings() {
        pluggyCategoryRepository.saveAll(List.of(
                new PluggyCategory("99990000", "Custom Cat", "Categoria Customizada", null, NOW)
        ));
        UUID lumoCatId = UUID.fromString("10000000-0000-0000-0000-000000000006");
        pluggyCategoryMappingRepository.save(new PluggyCategoryMapping("99990000", lumoCatId, NOW));

        assertThat(pluggyCategoryMappingRepository.findByPluggyCategoryId("99990000")).isPresent();
        assertThat(pluggyCategoryMappingRepository.deleteByPluggyCategoryId("99990000")).isTrue();
        assertThat(pluggyCategoryMappingRepository.findByPluggyCategoryId("99990000")).isEmpty();
    }

    @Test
    @Transactional
    void shouldPreserveMonthlyBudgetTransactionsWhenDeletingConnectionOrBankItem() {
        MonthlyBudget budget = monthlyBudgetRepository.save(MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW));
        Transaction budgetTx = transactionRepository.save(Transaction.createManual(
                budget.getId(), TransactionType.EXPENSE, "Supermercado", Money.positive(new BigDecimal("150.00")),
                TransactionStatus.SETTLED, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1),
                null, null, null, LocalDate.of(2026, 12, 1), NOW
        ));

        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc", null, null, NOW)
        );
        BankItem item = bankItemRepository.save(
                BankItem.create(conn.getId(), "ext-item-del", 201, "Nubank", BankItemExecutionStatus.UPDATED, NOW)
        );
        BankAccount account = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-acc-del", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Conta", null, "BRL", BigDecimal.TEN, null, null, null, null, null, NOW
        ));
        BankTransaction bankTx = BankTransaction.create(
                account.getId(), null, "ext-tx-del", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 1), "Supermercado", null, new BigDecimal("150.00"),
                null, null, null, null, false, true, NOW
        );
        bankTx.markImported(budgetTx.getId(), NOW);
        bankTransactionRepository.save(bankTx);

        connectionRepository.deleteById(conn.getId());

        assertThat(bankItemRepository.findById(item.getId())).isEmpty();
        assertThat(transactionRepository.findById(budgetTx.getId())).isPresent();
    }

    @Test
    void shouldReturnLinkedBankTransactionAndBillToPendingReviewWhenBudgetTransactionDeleted() {
        UUID[] ids = seedLinkedBankTxAndBill();
        UUID budgetTxId1 = ids[0];
        UUID bankTxId = ids[1];
        UUID budgetTxId2 = ids[2];
        UUID billId = ids[3];

        deleteTransactionUseCase.execute(budgetTxId1);
        deleteTransactionUseCase.execute(budgetTxId2);

        BankTransaction unlinkedTx = bankTransactionRepository.findById(bankTxId).orElseThrow();
        assertThat(unlinkedTx.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
        assertThat(unlinkedTx.getLinkedTransactionId()).isNull();

        CreditCardBill unlinkedBill = creditCardBillRepository.findById(billId).orElseThrow();
        assertThat(unlinkedBill.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
        assertThat(unlinkedBill.getLinkedTransactionId()).isNull();
    }

    @Test
    @Transactional
    void shouldFindBankTransactionsByConnectionAndExternalIds() {
        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc", null, null, NOW)
        );
        BankItem item = bankItemRepository.save(
                BankItem.create(conn.getId(), "ext-item-q", 201, "Inter", BankItemExecutionStatus.UPDATED, NOW)
        );
        BankAccount acc = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-acc-q", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Inter", null, "BRL", BigDecimal.TEN, null, null, null, null, null, NOW
        ));
        bankTransactionRepository.save(BankTransaction.create(
                acc.getId(), null, "ext-tx-q1", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 2), "Café", null, new BigDecimal("15.00"),
                null, null, null, null, false, true, NOW
        ));

        List<BankTransaction> found = bankTransactionRepository.findByConnectionIdAndExternalTransactionIds(
                conn.getId(), List.of("ext-tx-q1", "missing")
        );
        assertThat(found).hasSize(1);
        assertThat(found.getFirst().getExternalTransactionId()).isEqualTo("ext-tx-q1");
    }

    @Transactional
    UUID[] seedLinkedBankTxAndBill() {
        MonthlyBudget budget = monthlyBudgetRepository.save(MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW));
        Transaction t1 = transactionRepository.save(Transaction.createManual(
                budget.getId(), TransactionType.EXPENSE, "Mercado", Money.positive(new BigDecimal("100.00")),
                TransactionStatus.SETTLED, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1),
                null, null, null, LocalDate.of(2026, 12, 1), NOW
        ));
        Transaction t2 = transactionRepository.save(Transaction.createManual(
                budget.getId(), TransactionType.EXPENSE, "Fatura", Money.positive(new BigDecimal("500.00")),
                TransactionStatus.ESTIMATED, LocalDate.of(2026, 12, 10), null,
                null, null, null, LocalDate.of(2026, 12, 1), NOW
        ));
        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc", null, null, NOW)
        );
        BankItem item = bankItemRepository.save(
                BankItem.create(conn.getId(), "ext-item-u", 201, "Nubank", BankItemExecutionStatus.UPDATED, NOW)
        );
        BankAccount bankAcc = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-bank-u", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Conta", null, "BRL", BigDecimal.TEN, null, null, null, null, null, NOW
        ));
        BankAccount cardAcc = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-card-u", BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD,
                "Cartão", null, "BRL", new BigDecimal("500.00"), new BigDecimal("5000.00"),
                new BigDecimal("4500.00"), LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 10), null, NOW
        ));
        BankTransaction bankTx = BankTransaction.create(
                bankAcc.getId(), null, "ext-tx-u", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 1), "Mercado", null, new BigDecimal("100.00"),
                null, null, null, null, false, true, NOW
        );
        bankTx.markImported(t1.getId(), NOW);
        bankTransactionRepository.save(bankTx);

        CreditCardBill bill = CreditCardBill.create(
                cardAcc.getId(), "OPEN:2026-12-10", CreditCardBillStatus.OPEN,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 3), new BigDecimal("500.00"), true, NOW
        );
        bill.markReconciled(t2.getId(), NOW);
        creditCardBillRepository.save(bill);

        return new UUID[]{t1.getId(), bankTx.getId(), t2.getId(), bill.getId()};
    }
}
