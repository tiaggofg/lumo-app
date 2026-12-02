package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BankItemRepository {

    BankItem save(BankItem item);

    Optional<BankItem> findById(UUID id);

    List<BankItem> findByPluggyConnectionId(UUID pluggyConnectionId);

    Optional<BankItem> findByPluggyConnectionIdAndExternalItemId(UUID pluggyConnectionId, String externalItemId);

    List<BankItem> findAllActive();

    void deleteById(UUID id);
}
