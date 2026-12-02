package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.application.transaction.OpenFinanceUnlinkPort;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class OpenFinanceUnlinkAdapter implements OpenFinanceUnlinkPort {

    private final BankTransactionRepository bankTransactionRepository;
    private final CreditCardBillRepository creditCardBillRepository;
    private final BankAccountRepository bankAccountRepository;

    @Inject
    public OpenFinanceUnlinkAdapter(
            BankTransactionRepository bankTransactionRepository,
            CreditCardBillRepository creditCardBillRepository,
            BankAccountRepository bankAccountRepository
    ) {
        this.bankTransactionRepository = bankTransactionRepository;
        this.creditCardBillRepository = creditCardBillRepository;
        this.bankAccountRepository = bankAccountRepository;
    }

    @Override
    public void unlinkTransaction(UUID transactionId, Instant now) {
        List<BankTransaction> linkedBankTxs = bankTransactionRepository.findByLinkedTransactionId(transactionId);
        for (BankTransaction bankTx : linkedBankTxs) {
            BankAccount account = bankAccountRepository.findById(bankTx.getBankAccountId()).orElse(null);
            boolean isCard = account != null && account.isCreditCard();
            boolean syncToInbox = account == null || account.isSyncToInbox();
            bankTx.unlinkTransaction(isCard, syncToInbox, now);
            bankTransactionRepository.save(bankTx);
        }

        List<CreditCardBill> linkedBills = creditCardBillRepository.findByLinkedTransactionId(transactionId);
        for (CreditCardBill bill : linkedBills) {
            BankAccount account = bankAccountRepository.findById(bill.getBankAccountId()).orElse(null);
            boolean syncToInbox = account == null || account.isSyncToInbox();
            bill.unlinkTransaction(syncToInbox, now);
            creditCardBillRepository.save(bill);
        }
    }
}
