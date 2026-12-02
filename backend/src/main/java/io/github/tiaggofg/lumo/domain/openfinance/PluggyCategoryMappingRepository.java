package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.List;
import java.util.Optional;

public interface PluggyCategoryMappingRepository {

    PluggyCategoryMapping save(PluggyCategoryMapping mapping);

    Optional<PluggyCategoryMapping> findByPluggyCategoryId(String pluggyCategoryId);

    List<PluggyCategoryMapping> findAll();

    boolean deleteByPluggyCategoryId(String pluggyCategoryId);
}
