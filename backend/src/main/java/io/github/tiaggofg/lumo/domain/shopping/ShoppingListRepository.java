package io.github.tiaggofg.lumo.domain.shopping;

import java.util.Optional;
import java.util.UUID;

public interface ShoppingListRepository {

    ShoppingList save(ShoppingList shoppingList);

    Optional<ShoppingList> findById(UUID id);

    void deleteById(UUID id);
}
