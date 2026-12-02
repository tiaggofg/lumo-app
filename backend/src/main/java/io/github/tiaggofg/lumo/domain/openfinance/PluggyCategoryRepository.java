package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.List;
import java.util.Optional;

public interface PluggyCategoryRepository {

    void saveAll(List<PluggyCategory> categories);

    Optional<PluggyCategory> findById(String id);

    List<PluggyCategory> findAll();
}
