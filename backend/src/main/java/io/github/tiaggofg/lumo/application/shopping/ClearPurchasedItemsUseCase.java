package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.inject.Inject;

import java.time.Clock;
import java.util.UUID;

@Command
public class ClearPurchasedItemsUseCase {

    private final ShoppingListRepository listRepository;
    private final ShoppingListItemRepository itemRepository;
    private final Clock clock;

    @Inject
    public ClearPurchasedItemsUseCase(
            ShoppingListRepository listRepository,
            ShoppingListItemRepository itemRepository,
            Clock clock
    ) {
        this.listRepository = listRepository;
        this.itemRepository = itemRepository;
        this.clock = clock;
    }

    public int execute(UUID listId) {
        ShoppingList list = listRepository.findById(listId)
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + listId));
        list.ensureActiveForMutation();

        int removed = itemRepository.deletePurchasedByListId(listId);
        list.touch(clock.instant());
        listRepository.save(list);
        return removed;
    }
}
