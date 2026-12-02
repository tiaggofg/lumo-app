package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEvent;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEventRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.UUID;

@ApplicationScoped
public class JpaPluggyWebhookEventRepository implements PluggyWebhookEventRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaPluggyWebhookEventRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public boolean existsByConnectionIdAndEventId(UUID pluggyConnectionId, String eventId) {
        Long count = entityManager.createQuery(
                        "SELECT COUNT(e) FROM PluggyWebhookEventJpaEntity e WHERE e.pluggyConnectionId = :connId AND e.eventId = :eventId",
                        Long.class
                )
                .setParameter("connId", pluggyConnectionId)
                .setParameter("eventId", eventId)
                .getSingleResult();
        return count != null && count > 0;
    }

    @Override
    public void save(PluggyWebhookEvent event) {
        entityManager.persist(PluggyWebhookEventJpaEntity.fromDomain(event));
        entityManager.flush();
    }
}
