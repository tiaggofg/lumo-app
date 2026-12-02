package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JpaBankItemRepository implements BankItemRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaBankItemRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public BankItem save(BankItem item) {
        BankItemJpaEntity merged = entityManager.merge(BankItemJpaEntity.fromDomain(item));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public Optional<BankItem> findById(UUID id) {
        return Optional.ofNullable(entityManager.find(BankItemJpaEntity.class, id))
                .map(BankItemJpaEntity::toDomain);
    }

    @Override
    public List<BankItem> findByPluggyConnectionId(UUID pluggyConnectionId) {
        return entityManager.createQuery(
                        "SELECT i FROM BankItemJpaEntity i WHERE i.pluggyConnectionId = :connId ORDER BY i.connectorName ASC, i.createdAt ASC",
                        BankItemJpaEntity.class
                )
                .setParameter("connId", pluggyConnectionId)
                .getResultStream()
                .map(BankItemJpaEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<BankItem> findByPluggyConnectionIdAndExternalItemId(UUID pluggyConnectionId, String externalItemId) {
        return entityManager.createQuery(
                        "SELECT i FROM BankItemJpaEntity i WHERE i.pluggyConnectionId = :connId AND i.externalItemId = :extId",
                        BankItemJpaEntity.class
                )
                .setParameter("connId", pluggyConnectionId)
                .setParameter("extId", externalItemId)
                .getResultStream()
                .findFirst()
                .map(BankItemJpaEntity::toDomain);
    }

    @Override
    public List<BankItem> findAllActive() {
        return entityManager.createQuery(
                        """
                        SELECT i FROM BankItemJpaEntity i
                        JOIN PluggyConnectionJpaEntity c ON c.id = i.pluggyConnectionId
                        WHERE c.active = true
                        ORDER BY i.connectorName ASC, i.createdAt ASC
                        """,
                        BankItemJpaEntity.class
                )
                .getResultStream()
                .map(BankItemJpaEntity::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        BankItemJpaEntity entity = entityManager.find(BankItemJpaEntity.class, id);
        if (entity != null) {
            entityManager.remove(entity);
            entityManager.flush();
            entityManager.clear();
        }
    }
}
