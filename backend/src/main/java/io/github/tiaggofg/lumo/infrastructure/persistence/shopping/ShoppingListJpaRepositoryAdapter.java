package io.github.tiaggofg.lumo.infrastructure.persistence.shopping;

import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class ShoppingListJpaRepositoryAdapter implements ShoppingListRepository {

    private final EntityManager entityManager;

    @Inject
    public ShoppingListJpaRepositoryAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public ShoppingList save(ShoppingList shoppingList) {
        ShoppingListJpaEntity merged = entityManager.merge(ShoppingListJpaEntity.fromDomain(shoppingList));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public Optional<ShoppingList> findById(UUID id) {
        ShoppingListJpaEntity entity = entityManager.find(ShoppingListJpaEntity.class, id);
        return Optional.ofNullable(entity).map(ShoppingListJpaEntity::toDomain);
    }

    @Override
    public void deleteById(UUID id) {
        ShoppingListJpaEntity entity = entityManager.find(ShoppingListJpaEntity.class, id);
        if (entity != null) {
            entityManager.remove(entity);
            entityManager.flush();
        }
    }
}
