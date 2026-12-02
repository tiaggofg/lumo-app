package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BankAccountRepository {

    BankAccount save(BankAccount account);

    Optional<BankAccount> findById(UUID id);

    List<BankAccount> findByBankItemId(UUID bankItemId);

    Optional<BankAccount> findByBankItemIdAndExternalAccountId(UUID bankItemId, String externalAccountId);

    List<BankAccount> findAll();
}
