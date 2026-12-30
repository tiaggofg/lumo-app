package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItem;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Command
public class SetShoppingListItemPurchasedUseCase {

    private final ShoppingListRepository listRepository;
    private final ShoppingListItemRepository itemRepository;
    private final Clock clock;

    @Inject
    public SetShoppingListItemPurchasedUseCase(
            ShoppingListRepository listRepository,
            ShoppingListItemRepository itemRepository,
            Clock clock
    ) {
        this.listRepository = listRepository;
        this.itemRepository = itemRepository;
        this.clock = clock;
    }

    public ShoppingListReadModelPort.ShoppingListItemOutput execute(UUID listId, UUID itemId, boolean purchased) {
        ShoppingList list = listRepository.findById(listId)
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + listId));
        list.ensureActiveForMutation();

        ShoppingListItem item = itemRepository.findByIdAndListId(itemId, listId)
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingListItem not found: " + itemId));

        Instant now = clock.instant();
        item.markPurchased(purchased, now);
        ShoppingListItem saved = itemRepository.save(item);
        list.touch(now);
        listRepository.save(list);
        return ShoppingListReadModelPort.ShoppingListItemOutput.fromDomain(saved);
    }
}
