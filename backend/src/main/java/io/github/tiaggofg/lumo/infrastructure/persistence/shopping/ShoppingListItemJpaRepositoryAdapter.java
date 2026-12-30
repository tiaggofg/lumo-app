package io.github.tiaggofg.lumo.infrastructure.persistence.shopping;

import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItem;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class ShoppingListItemJpaRepositoryAdapter implements ShoppingListItemRepository {

    private static final String PARAM_LIST_ID = "listId";

    private final EntityManager entityManager;

    @Inject
    public ShoppingListItemJpaRepositoryAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public ShoppingListItem save(ShoppingListItem item) {
        ShoppingListItemJpaEntity merged = entityManager.merge(ShoppingListItemJpaEntity.fromDomain(item));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public List<ShoppingListItem> saveAll(List<ShoppingListItem> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        List<ShoppingListItemJpaEntity> merged = new ArrayList<>(items.size());
        for (ShoppingListItem item : items) {
            merged.add(entityManager.merge(ShoppingListItemJpaEntity.fromDomain(item)));
        }
        entityManager.flush();
        return merged.stream().map(ShoppingListItemJpaEntity::toDomain).toList();
    }

    @Override
    public Optional<ShoppingListItem> findByIdAndListId(UUID id, UUID shoppingListId) {
        return entityManager.createQuery(
                        "SELECT i FROM ShoppingListItemJpaEntity i WHERE i.id = :id AND i.shoppingListId = :listId",
                        ShoppingListItemJpaEntity.class)
                .setParameter("id", id)
                .setParameter(PARAM_LIST_ID, shoppingListId)
                .getResultStream()
                .findFirst()
                .map(ShoppingListItemJpaEntity::toDomain);
    }

    @Override
    public List<ShoppingListItem> findAllByListIdOrdered(UUID shoppingListId) {
        return entityManager.createQuery(
                        "SELECT i FROM ShoppingListItemJpaEntity i WHERE i.shoppingListId = :listId ORDER BY i.createdAt ASC, i.id ASC",
                        ShoppingListItemJpaEntity.class)
                .setParameter(PARAM_LIST_ID, shoppingListId)
                .getResultList()
                .stream()
                .map(ShoppingListItemJpaEntity::toDomain)
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        ShoppingListItemJpaEntity entity = entityManager.find(ShoppingListItemJpaEntity.class, id);
        if (entity != null) {
            entityManager.remove(entity);
            entityManager.flush();
        }
    }

    @Override
    public int deletePurchasedByListId(UUID shoppingListId) {
        int deleted = entityManager.createQuery(
                        "DELETE FROM ShoppingListItemJpaEntity i WHERE i.shoppingListId = :listId AND i.purchased = true")
                .setParameter(PARAM_LIST_ID, shoppingListId)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
        return deleted;
    }

    @Override
    public int uncheckAllByListId(UUID shoppingListId, Instant now) {
        int updated = entityManager.createQuery(
                        "UPDATE ShoppingListItemJpaEntity i SET i.purchased = false, i.updatedAt = :now WHERE i.shoppingListId = :listId AND i.purchased = true")
                .setParameter(PARAM_LIST_ID, shoppingListId)
                .setParameter("now", now)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();
        return updated;
    }
}
