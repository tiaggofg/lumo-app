package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Command
public class DeleteShoppingListItemUseCase {

    private final ShoppingListRepository listRepository;
    private final ShoppingListItemRepository itemRepository;
    private final Clock clock;

    @Inject
    public DeleteShoppingListItemUseCase(
            ShoppingListRepository listRepository,
            ShoppingListItemRepository itemRepository,
            Clock clock
    ) {
        this.listRepository = listRepository;
        this.itemRepository = itemRepository;
        this.clock = clock;
    }

    public void execute(UUID listId, UUID itemId) {
        ShoppingList list = listRepository.findById(listId)
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + listId));
        list.ensureActiveForMutation();

        if (itemRepository.findByIdAndListId(itemId, listId).isEmpty()) {
            throw new ResourceNotFoundException("ShoppingListItem not found: " + itemId);
        }

        Instant now = clock.instant();
        itemRepository.deleteById(itemId);
        list.touch(now);
        listRepository.save(list);
    }
}
