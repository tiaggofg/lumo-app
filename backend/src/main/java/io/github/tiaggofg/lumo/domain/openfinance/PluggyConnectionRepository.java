package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PluggyConnectionRepository {

    PluggyConnection save(PluggyConnection connection);

    Optional<PluggyConnection> findById(UUID id);

    Optional<PluggyConnection> findByClientId(UUID clientId);

    List<PluggyConnection> findAll();

    List<PluggyConnection> findAllActive();

    void deleteById(UUID id);
}
