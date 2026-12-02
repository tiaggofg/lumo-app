package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategory;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Command
public class SyncPluggyCategoriesUseCase {

    private final PluggyConnectionRepository connectionRepository;
    private final PluggyCategoryRepository categoryRepository;
    private final PluggyClientPort pluggyClient;
    private final PluggyApiKeyCacheService apiKeyCache;
    private final Clock clock;

    @Inject
    public SyncPluggyCategoriesUseCase(
            PluggyConnectionRepository connectionRepository,
            PluggyCategoryRepository categoryRepository,
            PluggyClientPort pluggyClient,
            PluggyApiKeyCacheService apiKeyCache,
            Clock clock
    ) {
        this.connectionRepository = Objects.requireNonNull(connectionRepository);
        this.categoryRepository = Objects.requireNonNull(categoryRepository);
        this.pluggyClient = Objects.requireNonNull(pluggyClient);
        this.apiKeyCache = Objects.requireNonNull(apiKeyCache);
        this.clock = Objects.requireNonNull(clock);
    }

    public int execute() {
        List<PluggyConnection> activeConnections = connectionRepository.findAllActive();
        if (activeConnections.isEmpty()) {
            throw new BusinessRuleViolationException("Cadastre uma conexão Pluggy ativa antes de atualizar o catálogo de categorias.");
        }
        PluggyConnection connection = activeConnections.getFirst();
        List<PluggyClientPort.PluggyCategoryPayload> remoteCategories = apiKeyCache.executeWithApiKey(
                connection,
                pluggyClient::listCategories
        );
        Instant now = clock.instant();
        List<PluggyCategory> categories = remoteCategories.stream()
                .filter(c -> c.id() != null && !c.id().isBlank())
                .map(c -> new PluggyCategory(c.id(), c.description(), c.descriptionTranslated(), c.parentId(), now))
                .toList();
        categoryRepository.saveAll(categories);
        return categories.size();
    }
}
