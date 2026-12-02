package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategory;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class JpaPluggyCategoryRepository implements PluggyCategoryRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaPluggyCategoryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void saveAll(List<PluggyCategory> categories) {
        for (PluggyCategory category : categories) {
            entityManager.merge(PluggyCategoryJpaEntity.fromDomain(category));
        }
        entityManager.flush();
    }

    @Override
    public Optional<PluggyCategory> findById(String id) {
        return Optional.ofNullable(entityManager.find(PluggyCategoryJpaEntity.class, id))
                .map(PluggyCategoryJpaEntity::toDomain);
    }

    @Override
    public List<PluggyCategory> findAll() {
        return entityManager.createQuery(
                        "SELECT c FROM PluggyCategoryJpaEntity c ORDER BY c.descriptionTranslated ASC",
                        PluggyCategoryJpaEntity.class
                )
                .getResultStream()
                .map(PluggyCategoryJpaEntity::toDomain)
                .toList();
    }
}
