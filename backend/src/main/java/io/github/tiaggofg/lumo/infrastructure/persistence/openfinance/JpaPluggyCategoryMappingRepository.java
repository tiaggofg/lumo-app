package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMappingRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class JpaPluggyCategoryMappingRepository implements PluggyCategoryMappingRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaPluggyCategoryMappingRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public PluggyCategoryMapping save(PluggyCategoryMapping mapping) {
        PluggyCategoryMappingJpaEntity merged = entityManager.merge(PluggyCategoryMappingJpaEntity.fromDomain(mapping));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public Optional<PluggyCategoryMapping> findByPluggyCategoryId(String pluggyCategoryId) {
        return Optional.ofNullable(entityManager.find(PluggyCategoryMappingJpaEntity.class, pluggyCategoryId))
                .map(PluggyCategoryMappingJpaEntity::toDomain);
    }

    @Override
    public List<PluggyCategoryMapping> findAll() {
        return entityManager.createQuery(
                        "SELECT m FROM PluggyCategoryMappingJpaEntity m",
                        PluggyCategoryMappingJpaEntity.class
                )
                .getResultStream()
                .map(PluggyCategoryMappingJpaEntity::toDomain)
                .toList();
    }

    @Override
    public boolean deleteByPluggyCategoryId(String pluggyCategoryId) {
        PluggyCategoryMappingJpaEntity entity = entityManager.find(PluggyCategoryMappingJpaEntity.class, pluggyCategoryId);
        if (entity == null) {
            return false;
        }
        entityManager.remove(entity);
        entityManager.flush();
        return true;
    }
}
