package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.catalog.BeneficiaryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Command
public class UpdateBankAccountConfigUseCase {

    private final BankAccountRepository bankAccountRepository;
    private final BankTransactionRepository bankTransactionRepository;
    private final CreditCardBillRepository creditCardBillRepository;
    private final BeneficiaryRepository beneficiaryRepository;
    private final Clock clock;

    @Inject
    public UpdateBankAccountConfigUseCase(
            BankAccountRepository bankAccountRepository,
            BankTransactionRepository bankTransactionRepository,
            CreditCardBillRepository creditCardBillRepository,
            BeneficiaryRepository beneficiaryRepository,
            Clock clock
    ) {
        this.bankAccountRepository = Objects.requireNonNull(bankAccountRepository);
        this.bankTransactionRepository = Objects.requireNonNull(bankTransactionRepository);
        this.creditCardBillRepository = Objects.requireNonNull(creditCardBillRepository);
        this.beneficiaryRepository = Objects.requireNonNull(beneficiaryRepository);
        this.clock = Objects.requireNonNull(clock);
    }

    public BankAccount execute(UUID accountId, String customName, UUID defaultBeneficiaryId, boolean syncToInbox) {
        BankAccount account = bankAccountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + accountId));

        if (defaultBeneficiaryId != null && beneficiaryRepository.findById(defaultBeneficiaryId).isEmpty()) {
            throw new ResourceNotFoundException("Beneficiary not found: " + defaultBeneficiaryId);
        }

        Instant now = clock.instant();
        boolean syncFlagChanged = account.isSyncToInbox() != syncToInbox;
        account.updateConfig(customName, defaultBeneficiaryId, syncToInbox, now);
        BankAccount saved = bankAccountRepository.save(account);

        if (syncFlagChanged) {
            if (saved.isCreditCard()) {
                List<CreditCardBill> bills = creditCardBillRepository.findByBankAccountId(saved.getId());
                for (CreditCardBill bill : bills) {
                    bill.updateEligibility(syncToInbox, now);
                    creditCardBillRepository.save(bill);
                }
            } else {
                List<BankTransaction> txs = bankTransactionRepository.findByBankAccountId(saved.getId());
                for (BankTransaction tx : txs) {
                    tx.updateEligibility(false, syncToInbox, now);
                    bankTransactionRepository.save(tx);
                }
            }
        }
        return saved;
    }
}
