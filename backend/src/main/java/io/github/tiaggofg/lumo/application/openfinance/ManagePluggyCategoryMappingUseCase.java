package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.catalog.Category;
import io.github.tiaggofg.lumo.domain.catalog.CategoryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMappingRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryRepository;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.inject.Inject;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Command
public class ManagePluggyCategoryMappingUseCase {

    private final PluggyCategoryRepository pluggyCategoryRepository;
    private final PluggyCategoryMappingRepository mappingRepository;
    private final CategoryRepository categoryRepository;
    private final OpenFinanceReadModelPort readModel;
    private final Clock clock;

    @Inject
    public ManagePluggyCategoryMappingUseCase(
            PluggyCategoryRepository pluggyCategoryRepository,
            PluggyCategoryMappingRepository mappingRepository,
            CategoryRepository categoryRepository,
            OpenFinanceReadModelPort readModel,
            Clock clock
    ) {
        this.pluggyCategoryRepository = Objects.requireNonNull(pluggyCategoryRepository);
        this.mappingRepository = Objects.requireNonNull(mappingRepository);
        this.categoryRepository = Objects.requireNonNull(categoryRepository);
        this.readModel = Objects.requireNonNull(readModel);
        this.clock = Objects.requireNonNull(clock);
    }

    public List<OpenFinanceReadModelPort.CategoryMappingView> list(String search) {
        return readModel.listCategoryMappings(search);
    }

    public PluggyCategoryMapping upsert(String pluggyCategoryId, UUID lumoCategoryId) {
        if (pluggyCategoryRepository.findById(pluggyCategoryId).isEmpty()) {
            throw new ResourceNotFoundException("Pluggy category not found: " + pluggyCategoryId);
        }

        Category lumoCategory = categoryRepository.findById(lumoCategoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Lumo category not found: " + lumoCategoryId));

        if (!lumoCategory.isActive()) {
            throw new BusinessRuleViolationException("Não é possível mapear para uma categoria inativa do Lumo.");
        }

        return mappingRepository.save(new PluggyCategoryMapping(pluggyCategoryId, lumoCategoryId, clock.instant()));
    }

    public void delete(String pluggyCategoryId) {
        if (!mappingRepository.deleteByPluggyCategoryId(pluggyCategoryId)) {
            throw new ResourceNotFoundException("Pluggy category mapping not found: " + pluggyCategoryId);
        }
    }
}
