package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InboxHeuristicsAndMatcherTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final LocalDate DATE = LocalDate.of(2026, 12, 10);

    private final InboxHeuristicClassifier classifier = new InboxHeuristicClassifier();
    private final ReconciliationCandidateScorer scorer = new ReconciliationCandidateScorer();

    @Test
    void shouldDetectBillPaymentByPluggyCategoryId() {
        BankTransaction tx = bankTx(UUID.randomUUID(), BankTransactionDirection.DEBIT, DATE, "Débito automático", "500.00", "05070000");
        assertThat(classifier.classify(tx, List.of(), List.of()))
                .isEqualTo(InboxHeuristicHint.POSSIBLE_BILL_PAYMENT);
    }

    @Test
    void shouldDetectBillPaymentByDescriptionKeywordAccentInsensitive() {
        BankTransaction tx = bankTx(UUID.randomUUID(), BankTransactionDirection.DEBIT, DATE, "PAGAMENTO FATURA CARTÃO NUBANK", "1200.00", null);
        assertThat(classifier.classify(tx, List.of(), List.of()))
                .isEqualTo(InboxHeuristicHint.POSSIBLE_BILL_PAYMENT);
    }

    @Test
    void shouldDetectBillPaymentByMatchingCreditCardBillAmountAndDueDateWindow() {
        BankTransaction tx = bankTx(UUID.randomUUID(), BankTransactionDirection.DEBIT, DATE, "Debito Banco", "950.40", null);
        CreditCardBill bill = CreditCardBill.create(UUID.randomUUID(), "bill-1", CreditCardBillStatus.CLOSED,
                DATE.plusDays(3), DATE.minusDays(4), new BigDecimal("950.40"), true, NOW);

        assertThat(classifier.classify(tx, List.of(), List.of(bill)))
                .isEqualTo(InboxHeuristicHint.POSSIBLE_BILL_PAYMENT);
    }

    @Test
    void shouldNotFlagCreditTransactionAsBillPayment() {
        BankTransaction tx = bankTx(UUID.randomUUID(), BankTransactionDirection.CREDIT, DATE, "Estorno pagamento fatura", "500.00", "05070000");
        assertThat(classifier.classify(tx, List.of(), List.of()))
                .isEqualTo(InboxHeuristicHint.NONE);
    }

    @Test
    void shouldDetectInternalTransferAcrossDifferentAccountsWithinOneDay() {
        UUID acc1 = UUID.randomUUID();
        UUID acc2 = UUID.randomUUID();
        BankTransaction debit = bankTx(acc1, BankTransactionDirection.DEBIT, DATE, "Pix enviado", "750.00", null);
        BankTransaction credit = bankTx(acc2, BankTransactionDirection.CREDIT, DATE.plusDays(1), "Pix recebido", "750.00", null);

        assertThat(classifier.classify(debit, List.of(debit, credit), List.of()))
                .isEqualTo(InboxHeuristicHint.POSSIBLE_INTERNAL_TRANSFER);
    }

    @Test
    void shouldNotFlagSameAccountOrMoreThanOneDayApartAsInternalTransfer() {
        UUID acc1 = UUID.randomUUID();
        UUID acc2 = UUID.randomUUID();
        BankTransaction debit = bankTx(acc1, BankTransactionDirection.DEBIT, DATE, "Pix", "750.00", null);
        BankTransaction sameAccountCredit = bankTx(acc1, BankTransactionDirection.CREDIT, DATE, "Estorno", "750.00", null);
        BankTransaction farCredit = bankTx(acc2, BankTransactionDirection.CREDIT, DATE.plusDays(3), "Pix", "750.00", null);

        assertThat(classifier.classify(debit, List.of(sameAccountCredit, farCredit), List.of()))
                .isEqualTo(InboxHeuristicHint.NONE);
    }

    @Test
    void shouldRankExactTypeOpenStatusExactAmountAndCloseDateFirst() {
        UUID budgetId = UUID.randomUUID();
        var item = new ReconciliationCandidateScorer.InboxItemSnapshot(
                TransactionType.EXPENSE, new BigDecimal("180.00"), DATE, "Energia Elétrica"
        );
        var settledWrongType = new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                UUID.randomUUID(), budgetId, TransactionType.INCOME, "Salário", new BigDecimal("5000.00"),
                TransactionStatus.SETTLED, DATE, null, null, false
        );
        var pendingCloseAmount = new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                UUID.randomUUID(), budgetId, TransactionType.EXPENSE, "Água", new BigDecimal("175.00"),
                TransactionStatus.PENDING, DATE.plusDays(4), null, null, false
        );
        var estimatedExact = new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                UUID.randomUUID(), budgetId, TransactionType.EXPENSE, "Luz", new BigDecimal("180.00"),
                TransactionStatus.ESTIMATED, DATE.plusDays(1), null, null, true
        );

        var ranked = scorer.rank(item, List.of(settledWrongType, pendingCloseAmount, estimatedExact));

        assertThat(ranked).hasSize(3);
        assertThat(ranked.get(0).candidate().transactionId()).isEqualTo(estimatedExact.transactionId());
        assertThat(ranked.get(1).candidate().transactionId()).isEqualTo(pendingCloseAmount.transactionId());
        assertThat(ranked.get(2).candidate().transactionId()).isEqualTo(settledWrongType.transactionId());
    }

    @Test
    void shouldTieBreakByDateDistanceThenDescriptionAlphabetically() {
        UUID budgetId = UUID.randomUUID();
        var item = new ReconciliationCandidateScorer.InboxItemSnapshot(
                TransactionType.EXPENSE, new BigDecimal("100.00"), DATE, "Assinatura"
        );
        var b = new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                UUID.randomUUID(), budgetId, TransactionType.EXPENSE, "Beta", new BigDecimal("100.00"),
                TransactionStatus.PENDING, DATE, null, null, false
        );
        var a = new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                UUID.randomUUID(), budgetId, TransactionType.EXPENSE, "Alfa", new BigDecimal("100.00"),
                TransactionStatus.PENDING, DATE, null, null, false
        );

        var ranked = scorer.rank(item, List.of(b, a));
        assertThat(ranked.get(0).candidate().description()).isEqualTo("Alfa");
        assertThat(ranked.get(1).candidate().description()).isEqualTo("Beta");
    }

    @Test
    void shouldHandleEmptyCandidatesAndNullDueDatesGracefully() {
        var item = new ReconciliationCandidateScorer.InboxItemSnapshot(
                TransactionType.EXPENSE, new BigDecimal("50.00"), DATE, "Item"
        );
        assertThat(scorer.rank(item, List.of())).isEmpty();

        var noDueDate = new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                UUID.randomUUID(), UUID.randomUUID(), TransactionType.EXPENSE, "Sem vencimento",
                new BigDecimal("50.00"), TransactionStatus.PENDING, null, null, null, false
        );
        var ranked = scorer.rank(item, List.of(noDueDate));
        assertThat(ranked).hasSize(1);
    }

    @Test
    void shouldReturnNoneForZeroAmountTransaction() {
        BankTransaction zero = bankTx(UUID.randomUUID(), BankTransactionDirection.DEBIT, DATE, "Pagamento fatura", "0.00", "05070000");
        assertThat(classifier.classify(zero, List.of(), List.of())).isEqualTo(InboxHeuristicHint.NONE);
    }

    private BankTransaction bankTx(UUID accountId, BankTransactionDirection direction, LocalDate date, String desc, String amount, String catId) {
        return BankTransaction.create(
                accountId, null, UUID.randomUUID().toString(), direction, BankTransactionStatus.POSTED,
                date, desc, null, new BigDecimal(amount), catId, null, null, null, false, true, NOW
        );
    }
}
