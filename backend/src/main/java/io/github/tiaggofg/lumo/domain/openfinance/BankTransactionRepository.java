package io.github.tiaggofg.lumo.domain.openfinance;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BankTransactionRepository {

    BankTransaction save(BankTransaction transaction);

    Optional<BankTransaction> findById(UUID id);

    Optional<BankTransaction> findByBankAccountIdAndExternalTransactionId(UUID bankAccountId, String externalTransactionId);

    List<BankTransaction> findByBankAccountId(UUID bankAccountId);

    List<BankTransaction> findByCreditCardBillId(UUID creditCardBillId);

    List<BankTransaction> findByLinkedTransactionId(UUID transactionId);

    List<BankTransaction> findBankAccountTransactionsBetween(LocalDate fromDate, LocalDate toDate);

    List<BankTransaction> findByConnectionIdAndExternalTransactionIds(UUID pluggyConnectionId, List<String> externalTransactionIds);
}
