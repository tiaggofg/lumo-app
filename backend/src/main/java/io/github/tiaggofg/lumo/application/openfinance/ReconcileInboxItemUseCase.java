package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.shared.Money;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.Transaction;
import io.github.tiaggofg.lumo.domain.transaction.TransactionRepository;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;

@Command
public class ReconcileInboxItemUseCase {

    private final BankTransactionRepository bankTransactionRepository;
    private final CreditCardBillRepository creditCardBillRepository;
    private final TransactionRepository transactionRepository;
    private final Clock clock;

    @Inject
    public ReconcileInboxItemUseCase(
            BankTransactionRepository bankTransactionRepository,
            CreditCardBillRepository creditCardBillRepository,
            TransactionRepository transactionRepository,
            Clock clock
    ) {
        this.bankTransactionRepository = Objects.requireNonNull(bankTransactionRepository);
        this.creditCardBillRepository = Objects.requireNonNull(creditCardBillRepository);
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    public ReconcileResult execute(InboxSourceType sourceType, UUID sourceId, UUID targetTransactionId) {
        Transaction targetTx = transactionRepository.findById(targetTransactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + targetTransactionId));

        Instant now = clock.instant();
        LocalDate today = now.atZone(ZoneOffset.UTC).toLocalDate();

        BigDecimal actualAmount;
        TransactionStatus targetStatus;
        LocalDate paymentDate;

        if (sourceType == InboxSourceType.BANK_TRANSACTION) {
            BankTransaction bankTx = bankTransactionRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bank transaction not found: " + sourceId));
            bankTx.markReconciled(targetTx.getId(), now);
            actualAmount = bankTx.getAmount();
            targetStatus = bankTx.targetTransactionStatus();
            paymentDate = targetStatus == TransactionStatus.SETTLED ? bankTx.getTransactionDate() : null;
            bankTransactionRepository.save(bankTx);
        } else {
            CreditCardBill bill = creditCardBillRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Credit card bill not found: " + sourceId));
            bill.markReconciled(targetTx.getId(), now);
            actualAmount = bill.getTotalAmount();
            targetStatus = bill.targetTransactionStatus();
            paymentDate = targetStatus == TransactionStatus.SETTLED ? bill.getDueDate() : null;
            creditCardBillRepository.save(bill);
        }

        targetTx.updateDetails(
                targetTx.getType(),
                targetTx.getDescription(),
                Money.positive(actualAmount),
                targetStatus,
                targetTx.getDueDate(),
                paymentDate,
                targetTx.getNotes(),
                targetTx.getCategoryId(),
                targetTx.getBeneficiaryId(),
                targetTx.getOriginId(),
                today,
                now
        );
        transactionRepository.save(targetTx);

        return new ReconcileResult(
                sourceType,
                sourceId,
                targetTx.getId(),
                targetTx.getMonthlyBudgetId(),
                targetTx.getAmount().amount(),
                targetTx.getStatus(),
                targetTx.getPaymentDate()
        );
    }

    public record ReconcileResult(
            InboxSourceType sourceType,
            UUID sourceId,
            UUID transactionId,
            UUID monthlyBudgetId,
            BigDecimal updatedAmount,
            TransactionStatus updatedStatus,
            LocalDate paymentDate
    ) {
    }
}
