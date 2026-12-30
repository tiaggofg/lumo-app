package io.github.tiaggofg.lumo.domain.shopping;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShoppingListItemRepository {

    ShoppingListItem save(ShoppingListItem item);

    List<ShoppingListItem> saveAll(List<ShoppingListItem> items);

    Optional<ShoppingListItem> findByIdAndListId(UUID id, UUID shoppingListId);

    List<ShoppingListItem> findAllByListIdOrdered(UUID shoppingListId);

    void deleteById(UUID id);

    int deletePurchasedByListId(UUID shoppingListId);

    int uncheckAllByListId(UUID shoppingListId, Instant now);
}
