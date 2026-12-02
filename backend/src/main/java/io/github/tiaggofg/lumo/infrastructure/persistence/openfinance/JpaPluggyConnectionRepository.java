package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JpaPluggyConnectionRepository implements PluggyConnectionRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaPluggyConnectionRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public PluggyConnection save(PluggyConnection connection) {
        PluggyConnectionJpaEntity merged = entityManager.merge(PluggyConnectionJpaEntity.fromDomain(connection));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public Optional<PluggyConnection> findById(UUID id) {
        return Optional.ofNullable(entityManager.find(PluggyConnectionJpaEntity.class, id))
                .map(PluggyConnectionJpaEntity::toDomain);
    }

    @Override
    public Optional<PluggyConnection> findByClientId(UUID clientId) {
        return entityManager.createQuery(
                        "SELECT c FROM PluggyConnectionJpaEntity c WHERE c.clientId = :clientId",
                        PluggyConnectionJpaEntity.class
                )
                .setParameter("clientId", clientId)
                .getResultStream()
                .findFirst()
                .map(PluggyConnectionJpaEntity::toDomain);
    }

    @Override
    public List<PluggyConnection> findAll() {
        return entityManager.createQuery(
                        "SELECT c FROM PluggyConnectionJpaEntity c ORDER BY c.createdAt ASC",
                        PluggyConnectionJpaEntity.class
                )
                .getResultStream()
                .map(PluggyConnectionJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<PluggyConnection> findAllActive() {
        return entityManager.createQuery(
                        "SELECT c FROM PluggyConnectionJpaEntity c WHERE c.active = true ORDER BY c.createdAt ASC",
                        PluggyConnectionJpaEntity.class
                )
                .getResultStream()
                .map(PluggyConnectionJpaEntity::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        PluggyConnectionJpaEntity entity = entityManager.find(PluggyConnectionJpaEntity.class, id);
        if (entity != null) {
            entityManager.remove(entity);
            entityManager.flush();
            entityManager.clear();
        }
    }
}
