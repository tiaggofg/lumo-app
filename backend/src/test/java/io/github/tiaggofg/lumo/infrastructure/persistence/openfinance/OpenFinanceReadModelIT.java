package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.OpenFinanceReadModelPort;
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
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.shared.CompetenceMonth;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class OpenFinanceReadModelIT {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    @Inject EntityManager entityManager;
    @Inject PluggyConnectionRepository connectionRepository;
    @Inject BankItemRepository bankItemRepository;
    @Inject BankAccountRepository bankAccountRepository;
    @Inject CreditCardBillRepository creditCardBillRepository;
    @Inject BankTransactionRepository bankTransactionRepository;
    @Inject MonthlyBudgetRepository monthlyBudgetRepository;
    @Inject OpenFinanceReadModelPort readModel;

    private UUID bankAccId;
    private UUID cardAccId;
    private UUID openBillId;

    @BeforeEach
    @Transactional
    void setUp() {
        entityManager.createNativeQuery("DELETE FROM pluggy_webhook_events").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM credit_card_bills").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_accounts").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_items").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM pluggy_connections").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM monthly_budgets").executeUpdate();

        UUID familiaId = UUID.fromString("20000000-0000-0000-0000-000000000001");
        PluggyConnection conn = connectionRepository.save(
                PluggyConnection.create("Família", UUID.randomUUID(), "v1:enc", null, familiaId, NOW)
        );
        BankItem item = bankItemRepository.save(
                BankItem.create(conn.getId(), "ext-item-rm", 201, "Nubank", BankItemExecutionStatus.UPDATED, NOW)
        );
        BankAccount checking = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-acc-1", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Conta Corrente", "0001", "BRL", new BigDecimal("2500.50"), null, null, null, null, familiaId, NOW
        ));
        bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-acc-2", BankAccountType.BANK, BankAccountSubtype.SAVINGS_ACCOUNT,
                "Poupança", "0002", "BRL", new BigDecimal("1000.00"), null, null, null, null, familiaId, NOW
        ));
        BankAccount card = bankAccountRepository.save(BankAccount.create(
                item.getId(), "ext-cc-1", BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD,
                "Nubank Ultravioleta", "4321", "BRL", new BigDecimal("650.00"), new BigDecimal("10000.00"),
                new BigDecimal("9350.00"), LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12), familiaId, NOW
        ));
        bankAccId = checking.getId();
        cardAccId = card.getId();

        CreditCardBill closedBill = creditCardBillRepository.save(CreditCardBill.create(
                card.getId(), "bill-nov", CreditCardBillStatus.CLOSED,
                LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 5), new BigDecimal("400.00"), true, NOW
        ));
        CreditCardBill openBill = creditCardBillRepository.save(CreditCardBill.create(
                card.getId(), "OPEN:2026-12-12", CreditCardBillStatus.OPEN,
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 5), new BigDecimal("650.00"), true, NOW
        ));
        openBillId = openBill.getId();

        // Card purchases
        bankTransactionRepository.save(BankTransaction.create(
                card.getId(), openBill.getId(), "cc-tx-1", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 2), "Farmácia São Paulo", "Drogasil", new BigDecimal("150.00"),
                "12010000", "Farmácia", 1, 2, true, true, NOW
        ));
        bankTransactionRepository.save(BankTransaction.create(
                card.getId(), openBill.getId(), "cc-tx-2", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 3), "Supermercado Pão de Açúcar", "GPA", new BigDecimal("500.00"),
                "10010000", "Supermercados", null, null, true, true, NOW
        ));
        bankTransactionRepository.save(BankTransaction.create(
                card.getId(), closedBill.getId(), "cc-tx-3", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 11, 1), "Restaurante", null, new BigDecimal("400.00"),
                "10020000", "Restaurantes", null, null, true, true, NOW
        ));

        // Bank transactions
        bankTransactionRepository.save(BankTransaction.create(
                checking.getId(), null, "bk-tx-1", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 4), "Açougue Central", null, new BigDecimal("85.00"),
                "10010000", "Supermercados", null, null, false, true, NOW
        ));
        bankTransactionRepository.save(BankTransaction.create(
                checking.getId(), null, "bk-tx-zero", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 4), "Tarifa isenta", null, BigDecimal.ZERO,
                null, null, null, null, false, true, NOW
        ));

        monthlyBudgetRepository.save(MonthlyBudget.create(CompetenceMonth.parse("2026-12"), NOW));
    }

    @Test
    @Transactional
    void shouldReturnConsolidatedBalanceSortedAccountsAndPendingInboxCount() {
        var overview = readModel.getOverview();

        assertThat(overview.hasConnections()).isTrue();
        assertThat(overview.totalBankBalance()).isEqualByComparingTo("3500.50");
        assertThat(overview.bankAccounts()).hasSize(2);
        assertThat(overview.creditCards()).hasSize(1);
        // 1 eligible bank tx + 2 bills (open + closed); card purchases and zero-amount tx excluded
        assertThat(overview.pendingInboxCount()).isEqualTo(3L);
    }

    @Test
    @Transactional
    void shouldOrderOpenBillFirstAndFilterCardPurchasesAccentInsensitive() {
        var detail = readModel.getCreditCardDetail(cardAccId, null, "farmacia");

        assertThat(detail.bills()).hasSize(2);
        assertThat(detail.bills().getFirst().status()).isEqualTo(CreditCardBillStatus.OPEN);
        assertThat(detail.selectedBill().id()).isEqualTo(openBillId);
        assertThat(detail.purchases()).hasSize(1);
        assertThat(detail.purchases().getFirst().description()).isEqualTo("Farmácia São Paulo");
        assertThat(detail.purchases().getFirst().installmentNumber()).isEqualTo(1);
        assertThat(detail.filteredPurchasesTotal()).isEqualByComparingTo("150.00");
    }

    @Test
    @Transactional
    void shouldFilterInboxBySourceTypeCompetenceMonthAndAccentInsensitiveSearch() {
        var bankOnly = readModel.listInboxItems(new OpenFinanceReadModelPort.InboxFilter(
                InboxStatus.PENDING_REVIEW, bankAccId, InboxSourceType.BANK_TRANSACTION, "2026-12", "acougue"
        ));

        assertThat(bankOnly.pendingCount()).isEqualTo(3L);
        assertThat(bankOnly.items()).hasSize(1);
        var item = bankOnly.items().getFirst();
        assertThat(item.description()).isEqualTo("Açougue Central");
        assertThat(item.suggestedCategoryName()).isEqualTo("Alimentação");
        assertThat(item.suggestedBeneficiaryName()).isEqualTo("Família");
        assertThat(item.targetBudgetExists()).isTrue();
    }

    @Test
    @Transactional
    void shouldListCreditCardBillsAsConsolidatedInboxItems() {
        var billsOnly = readModel.listInboxItems(new OpenFinanceReadModelPort.InboxFilter(
                InboxStatus.PENDING_REVIEW, cardAccId, InboxSourceType.CREDIT_CARD_BILL, "2026-12", null
        ));

        assertThat(billsOnly.items()).hasSize(1);
        assertThat(billsOnly.items().getFirst().amount()).isEqualByComparingTo("650.00");
        assertThat(billsOnly.items().getFirst().billStatus()).isEqualTo(CreditCardBillStatus.OPEN);
        assertThat(billsOnly.items().getFirst().suggestedCategoryName()).isEqualTo("Cartão de Crédito");
    }

    @Test
    @Transactional
    void shouldSearchPluggyCategoryMappingsAccentInsensitive() {
        var results = readModel.listCategoryMappings("alimentacao");
        assertThat(results).isNotEmpty();
        assertThat(results).anyMatch(m -> "Alimentação".equals(m.lumoCategoryName()));
    }

    @Test
    @Transactional
    void shouldReturnEmptyBudgetCandidatesWhenMonthBudgetDoesNotExist() {
        assertThat(readModel.findBudgetTransactionCandidates("2025-01")).isEmpty();
    }

    @Test
    @Transactional
    void shouldReturnAllPurchasesWhenSearchBlank() {
        var detail = readModel.getCreditCardDetail(cardAccId, openBillId, "  ");
        assertThat(detail.purchases()).hasSize(2);
        assertThat(detail.filteredPurchasesTotal()).isEqualByComparingTo("650.00");
    }

    @Test
    @Transactional
    void shouldCountPendingItemsAccurately() {
        assertThat(readModel.countPendingInboxItems()).isEqualTo(3L);
    }
}
