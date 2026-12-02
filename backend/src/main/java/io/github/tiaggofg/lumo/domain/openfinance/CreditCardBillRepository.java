package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreditCardBillRepository {

    CreditCardBill save(CreditCardBill bill);

    Optional<CreditCardBill> findById(UUID id);

    List<CreditCardBill> findByBankAccountId(UUID bankAccountId);

    Optional<CreditCardBill> findByBankAccountIdAndExternalBillId(UUID bankAccountId, String externalBillId);

    List<CreditCardBill> findSyntheticOpenBillsByBankAccountId(UUID bankAccountId);

    List<CreditCardBill> findByLinkedTransactionId(UUID transactionId);

    List<CreditCardBill> findAll();
}
