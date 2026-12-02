package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Command
public class IgnoreAndRestoreInboxItemUseCase {

    private final BankTransactionRepository bankTransactionRepository;
    private final CreditCardBillRepository creditCardBillRepository;
    private final BankAccountRepository bankAccountRepository;
    private final Clock clock;

    @Inject
    public IgnoreAndRestoreInboxItemUseCase(
            BankTransactionRepository bankTransactionRepository,
            CreditCardBillRepository creditCardBillRepository,
            BankAccountRepository bankAccountRepository,
            Clock clock
    ) {
        this.bankTransactionRepository = Objects.requireNonNull(bankTransactionRepository);
        this.creditCardBillRepository = Objects.requireNonNull(creditCardBillRepository);
        this.bankAccountRepository = Objects.requireNonNull(bankAccountRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    public void ignore(InboxSourceType sourceType, UUID sourceId) {
        Instant now = clock.instant();
        if (sourceType == InboxSourceType.BANK_TRANSACTION) {
            BankTransaction tx = bankTransactionRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bank transaction not found: " + sourceId));
            tx.ignore(now);
            bankTransactionRepository.save(tx);
        } else {
            CreditCardBill bill = creditCardBillRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Credit card bill not found: " + sourceId));
            bill.ignore(now);
            creditCardBillRepository.save(bill);
        }
    }

    public void restore(InboxSourceType sourceType, UUID sourceId) {
        Instant now = clock.instant();
        if (sourceType == InboxSourceType.BANK_TRANSACTION) {
            BankTransaction tx = bankTransactionRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bank transaction not found: " + sourceId));
            BankAccount account = bankAccountRepository.findById(tx.getBankAccountId()).orElse(null);
            boolean isCard = account != null && account.isCreditCard();
            boolean syncToInbox = account == null || account.isSyncToInbox();
            tx.restore(isCard, syncToInbox, now);
            bankTransactionRepository.save(tx);
        } else {
            CreditCardBill bill = creditCardBillRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Credit card bill not found: " + sourceId));
            BankAccount account = bankAccountRepository.findById(bill.getBankAccountId()).orElse(null);
            boolean syncToInbox = account == null || account.isSyncToInbox();
            bill.restore(syncToInbox, now);
            creditCardBillRepository.save(bill);
        }
    }
}
