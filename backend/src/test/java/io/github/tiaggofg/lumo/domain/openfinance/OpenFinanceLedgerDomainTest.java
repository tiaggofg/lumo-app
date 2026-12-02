package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenFinanceLedgerDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 10);

    @Test
    void shouldNormalizeBankTransactionAmountToPositiveAndMapTypesAndStatus() {
        BankTransaction debit = BankTransaction.create(
                UUID.randomUUID(), null, "ext-1", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Supermercado", "Carrefour", new BigDecimal("-150.556"), "10010000", "Supermercados",
                null, null, false, true, NOW
        );

        assertThat(debit.getAmount()).isEqualByComparingTo("150.56");
        assertThat(debit.toTransactionType()).isEqualTo(TransactionType.EXPENSE);
        assertThat(debit.targetTransactionStatus()).isEqualTo(TransactionStatus.SETTLED);
        assertThat(debit.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);

        BankTransaction creditPending = BankTransaction.create(
                UUID.randomUUID(), null, "ext-2", BankTransactionDirection.CREDIT, BankTransactionStatus.PENDING,
                DATE, "Pix recebido", null, new BigDecimal("250.00"), null, null,
                null, null, false, true, NOW
        );
        assertThat(creditPending.toTransactionType()).isEqualTo(TransactionType.INCOME);
        assertThat(creditPending.targetTransactionStatus()).isEqualTo(TransactionStatus.PENDING);
    }

    @Test
    void shouldMarkZeroAmountOrCreditCardOrDisabledSyncTransactionsAsNotEligible() {
        BankTransaction zeroTx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-z", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Zero", null, BigDecimal.ZERO, null, null, null, null, false, true, NOW
        );
        assertThat(zeroTx.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
        assertThatThrownBy(() -> zeroTx.markImported(UUID.randomUUID(), NOW))
                .isInstanceOf(BusinessRuleViolationException.class);

        BankTransaction cardPurchase = BankTransaction.create(
                UUID.randomUUID(), UUID.randomUUID(), "ext-c", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Compra Cartão", null, new BigDecimal("99.90"), null, null, 1, 3, true, true, NOW
        );
        assertThat(cardPurchase.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);

        BankTransaction disabledInbox = BankTransaction.create(
                UUID.randomUUID(), null, "ext-d", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Conta ignorada", null, new BigDecimal("50.00"), null, null, null, null, false, false, NOW
        );
        assertThat(disabledInbox.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
    }

    @Test
    void shouldTruncateSuggestedDescriptionTo140CharsPreservingRawDescription() {
        String longDesc = "  " + "A".repeat(200) + "  ";
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-long", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, longDesc, null, new BigDecimal("10.00"), null, null, null, null, false, true, NOW
        );

        assertThat(tx.getDescription()).hasSize(200);
        assertThat(tx.suggestedDescription()).hasSize(140);
    }

    @Test
    void shouldTransitionBankTransactionThroughImportAndPreventDuplicateResolution() {
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-imp", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Padaria", null, new BigDecimal("25.00"), null, null, null, null, false, true, NOW
        );
        UUID linkedTxId = UUID.randomUUID();
        tx.markImported(linkedTxId, NOW.plusSeconds(5));

        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        assertThat(tx.getLinkedTransactionId()).isEqualTo(linkedTxId);

        assertThatThrownBy(() -> tx.markImported(UUID.randomUUID(), NOW.plusSeconds(10)))
                .isInstanceOf(ResourceConflictException.class);
        assertThatThrownBy(() -> tx.markReconciled(UUID.randomUUID(), NOW.plusSeconds(10)))
                .isInstanceOf(ResourceConflictException.class);
        assertThatThrownBy(() -> tx.ignore(NOW.plusSeconds(10)))
                .isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void shouldSupportIgnoreRestoreAndUnlinkOnBankTransaction() {
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-ign", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Transferência", null, new BigDecimal("100.00"), null, null, null, null, false, true, NOW
        );

        tx.ignore(NOW.plusSeconds(5));
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.IGNORED);

        tx.restore(false, true, NOW.plusSeconds(10));
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);

        UUID linkedTxId = UUID.randomUUID();
        tx.markReconciled(linkedTxId, NOW.plusSeconds(15));
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.RECONCILED);

        tx.unlinkTransaction(false, true, NOW.plusSeconds(20));
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
        assertThat(tx.getLinkedTransactionId()).isNull();
    }

    @Test
    void shouldPreserveImportedTransactionWhenDeletedAtProviderAndHidePendingOne() {
        BankTransaction pending = BankTransaction.create(
                UUID.randomUUID(), null, "ext-del-1", BankTransactionDirection.DEBIT, BankTransactionStatus.PENDING,
                DATE, "Pendente", null, new BigDecimal("40.00"), null, null, null, null, false, true, NOW
        );
        pending.markDeletedAtProvider(NOW.plusSeconds(10));
        assertThat(pending.isDeletedAtProvider()).isTrue();
        assertThat(pending.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);

        BankTransaction imported = BankTransaction.create(
                UUID.randomUUID(), null, "ext-del-2", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Importada", null, new BigDecimal("80.00"), null, null, null, null, false, true, NOW
        );
        UUID linked = UUID.randomUUID();
        imported.markImported(linked, NOW.plusSeconds(5));
        imported.markDeletedAtProvider(NOW.plusSeconds(10));
        assertThat(imported.isDeletedAtProvider()).isTrue();
        assertThat(imported.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        assertThat(imported.getLinkedTransactionId()).isEqualTo(linked);
    }

    @Test
    void shouldNotRegressResolvedStatusDuringBankTransactionSyncUpdate() {
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-sync", BankTransactionDirection.DEBIT, BankTransactionStatus.PENDING,
                DATE, "Mercado", null, new BigDecimal("50.00"), null, null, null, null, false, true, NOW
        );
        UUID linked = UUID.randomUUID();
        tx.markImported(linked, NOW.plusSeconds(5));

        tx.updateFromSync(null, BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED, DATE,
                "Mercado Atualizado", "Carrefour", new BigDecimal("52.00"), "10010000", "Supermercados",
                null, null, false, true, NOW.plusSeconds(20));

        assertThat(tx.getBankStatus()).isEqualTo(BankTransactionStatus.POSTED);
        assertThat(tx.getAmount()).isEqualByComparingTo("52.00");
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        assertThat(tx.getLinkedTransactionId()).isEqualTo(linked);
    }

    @Test
    void shouldCreateAndPromoteSyntheticOpenCreditCardBillPreservingLink() {
        String openExtId = CreditCardBill.syntheticOpenExternalId(DATE);
        CreditCardBill bill = CreditCardBill.create(
                UUID.randomUUID(), openExtId, CreditCardBillStatus.OPEN,
                DATE, DATE.minusDays(7), new BigDecimal("1200.00"), true, NOW
        );

        assertThat(bill.isSyntheticOpen()).isTrue();
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
        assertThat(bill.targetTransactionStatus()).isEqualTo(TransactionStatus.ESTIMATED);

        UUID linked = UUID.randomUUID();
        bill.markImported(linked, NOW.plusSeconds(10));

        bill.promoteOpenToClosed("pluggy-bill-99", CreditCardBillStatus.CLOSED,
                DATE, DATE.minusDays(7), new BigDecimal("1450.75"), true, NOW.plusSeconds(20));

        assertThat(bill.isSyntheticOpen()).isFalse();
        assertThat(bill.getExternalBillId()).isEqualTo("pluggy-bill-99");
        assertThat(bill.getStatus()).isEqualTo(CreditCardBillStatus.CLOSED);
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("1450.75");
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        assertThat(bill.getLinkedTransactionId()).isEqualTo(linked);
        assertThat(bill.targetTransactionStatus()).isEqualTo(TransactionStatus.PENDING);
    }

    @Test
    void shouldMapPaidBillToSettledAndRejectZeroTotalBillInInbox() {
        CreditCardBill paidBill = CreditCardBill.create(
                UUID.randomUUID(), "bill-paid", CreditCardBillStatus.PAID,
                DATE, DATE.minusDays(7), new BigDecimal("500.00"), true, NOW
        );
        assertThat(paidBill.targetTransactionStatus()).isEqualTo(TransactionStatus.SETTLED);

        CreditCardBill zeroBill = CreditCardBill.create(
                UUID.randomUUID(), "bill-zero", CreditCardBillStatus.OPEN,
                DATE, null, BigDecimal.ZERO, true, NOW
        );
        assertThat(zeroBill.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
        assertThatThrownBy(() -> zeroBill.markImported(UUID.randomUUID(), NOW))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldSupportIgnoreRestoreConflictAndUnlinkOnCreditCardBill() {
        CreditCardBill bill = CreditCardBill.create(
                UUID.randomUUID(), "bill-1", CreditCardBillStatus.CLOSED,
                DATE, DATE.minusDays(7), new BigDecimal("800.00"), true, NOW
        );

        bill.ignore(NOW.plusSeconds(1));
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.IGNORED);

        bill.restore(true, NOW.plusSeconds(2));
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);

        UUID txId = UUID.randomUUID();
        bill.markReconciled(txId, NOW.plusSeconds(3));
        assertThatThrownBy(() -> bill.markImported(UUID.randomUUID(), NOW.plusSeconds(4)))
                .isInstanceOf(ResourceConflictException.class);
        assertThatThrownBy(() -> bill.ignore(NOW.plusSeconds(4)))
                .isInstanceOf(ResourceConflictException.class);

        bill.unlinkTransaction(true, NOW.plusSeconds(5));
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
        assertThat(bill.getLinkedTransactionId()).isNull();
    }

    @Test
    void shouldUpdateEligibilityWhenAccountSyncToInboxToggles() {
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-tog", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Loja", null, new BigDecimal("35.00"), null, null, null, null, false, true, NOW
        );
        tx.updateEligibility(false, false, NOW.plusSeconds(5));
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
        tx.updateEligibility(false, true, NOW.plusSeconds(10));
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);

        CreditCardBill bill = CreditCardBill.create(
                UUID.randomUUID(), "bill-tog", CreditCardBillStatus.OPEN,
                DATE, null, new BigDecimal("100.00"), true, NOW
        );
        bill.updateEligibility(false, NOW.plusSeconds(5));
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
        bill.updateEligibility(true, NOW.plusSeconds(10));
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);
    }

    @Test
    void shouldValidatePluggyCategoryAndMappingAndWebhookEventRecords() {
        PluggyCategory category = new PluggyCategory("10010000", "Groceries", "Supermercados", "10000000", NOW);
        assertThat(category.descriptionTranslated()).isEqualTo("Supermercados");

        PluggyCategoryMapping mapping = new PluggyCategoryMapping("10010000", UUID.randomUUID(), NOW);
        assertThat(mapping.pluggyCategoryId()).isEqualTo("10010000");

        PluggyWebhookEvent event = PluggyWebhookEvent.create(UUID.randomUUID(), "evt-1", "item/updated", "item-1", NOW);
        assertThat(event.eventId()).isEqualTo("evt-1");
        assertThat(event.externalItemId()).isEqualTo("item-1");
    }

    @Test
    void shouldRejectRestoreWhenNotIgnored() {
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-r", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Teste", null, new BigDecimal("10.00"), null, null, null, null, false, true, NOW
        );
        assertThatThrownBy(() -> tx.restore(false, true, NOW))
                .isInstanceOf(BusinessRuleViolationException.class);

        CreditCardBill bill = CreditCardBill.create(
                UUID.randomUUID(), "bill-r", CreditCardBillStatus.OPEN,
                DATE, null, new BigDecimal("100.00"), true, NOW
        );
        assertThatThrownBy(() -> bill.restore(true, NOW))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldPromoteBillToNotEligibleWhenAmountDropsToZeroOnSync() {
        CreditCardBill bill = CreditCardBill.create(
                UUID.randomUUID(), "OPEN:2026-12-10", CreditCardBillStatus.OPEN,
                DATE, null, new BigDecimal("100.00"), true, NOW
        );
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.PENDING_REVIEW);

        bill.updateFromSync(CreditCardBillStatus.OPEN, DATE, null, BigDecimal.ZERO, true, NOW.plusSeconds(5));
        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
    }

    @Test
    void shouldKeepRawDescriptionFallbackWhenBlank() {
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-blank", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "   ", null, new BigDecimal("12.00"), null, null, null, null, false, true, NOW
        );
        assertThat(tx.getDescription()).isEqualTo("Movimentação bancária");
        assertThat(tx.suggestedDescription()).isEqualTo("Movimentação bancária");
    }

    @Test
    void shouldAllowAssigningBillAndHeuristicHintOnBankTransaction() {
        BankTransaction tx = BankTransaction.create(
                UUID.randomUUID(), null, "ext-h", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                DATE, "Pagamento fatura", null, new BigDecimal("500.00"), null, null, null, null, false, true, NOW
        );
        UUID billId = UUID.randomUUID();
        tx.assignBill(billId, NOW.plusSeconds(1));
        tx.updateHeuristicHint(InboxHeuristicHint.POSSIBLE_BILL_PAYMENT, NOW.plusSeconds(2));

        assertThat(tx.getCreditCardBillId()).isEqualTo(billId);
        assertThat(tx.getHeuristicHint()).isEqualTo(InboxHeuristicHint.POSSIBLE_BILL_PAYMENT);
    }
}
