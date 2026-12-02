package io.github.tiaggofg.lumo.domain.openfinance;

import java.text.Normalizer;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class InboxHeuristicClassifier {

    private static final Set<String> BILL_PAYMENT_PLUGGY_CATEGORY_IDS = Set.of("05070000");

    private static final List<String> BILL_PAYMENT_KEYWORDS = List.of(
            "pagamento de fatura",
            "pagamento fatura",
            "pagto fatura",
            "pgto fatura",
            "fatura cartao",
            "fatura do cartao",
            "credit card payment",
            "pagamento cartao"
    );

    public InboxHeuristicHint classify(
            BankTransaction transaction,
            List<BankTransaction> peerBankTransactions,
            List<CreditCardBill> knownBills
    ) {
        if (transaction == null || transaction.getAmount().signum() <= 0) {
            return InboxHeuristicHint.NONE;
        }
        if (isPossibleBillPayment(transaction, knownBills)) {
            return InboxHeuristicHint.POSSIBLE_BILL_PAYMENT;
        }
        if (isPossibleInternalTransfer(transaction, peerBankTransactions)) {
            return InboxHeuristicHint.POSSIBLE_INTERNAL_TRANSFER;
        }
        return InboxHeuristicHint.NONE;
    }

    private boolean isPossibleBillPayment(BankTransaction tx, List<CreditCardBill> knownBills) {
        if (tx.getDirection() != BankTransactionDirection.DEBIT) {
            return false;
        }
        if (tx.getPluggyCategoryId() != null && BILL_PAYMENT_PLUGGY_CATEGORY_IDS.contains(tx.getPluggyCategoryId())) {
            return true;
        }
        String normalizedDesc = normalize(tx.getDescription());
        for (String keyword : BILL_PAYMENT_KEYWORDS) {
            if (normalizedDesc.contains(keyword)) {
                return true;
            }
        }
        if (knownBills != null) {
            for (CreditCardBill bill : knownBills) {
                if (bill.getTotalAmount().compareTo(tx.getAmount()) == 0
                        && Math.abs(ChronoUnit.DAYS.between(bill.getDueDate(), tx.getTransactionDate())) <= 5) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isPossibleInternalTransfer(BankTransaction tx, List<BankTransaction> peerBankTransactions) {
        if (peerBankTransactions == null || peerBankTransactions.isEmpty()) {
            return false;
        }
        for (BankTransaction peer : peerBankTransactions) {
            if (peer.getId().equals(tx.getId())) {
                continue;
            }
            if (peer.getBankAccountId().equals(tx.getBankAccountId())) {
                continue;
            }
            if (peer.getDirection() == tx.getDirection()) {
                continue;
            }
            if (peer.getAmount().compareTo(tx.getAmount()) != 0) {
                continue;
            }
            long daysDiff = Math.abs(ChronoUnit.DAYS.between(tx.getTransactionDate(), peer.getTransactionDate()));
            if (daysDiff <= 1) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
