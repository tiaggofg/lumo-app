package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingItemUnit;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItem;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Command
public class UpdateShoppingListItemUseCase {

    private final ShoppingListRepository listRepository;
    private final ShoppingListItemRepository itemRepository;
    private final Clock clock;

    @Inject
    public UpdateShoppingListItemUseCase(
            ShoppingListRepository listRepository,
            ShoppingListItemRepository itemRepository,
            Clock clock
    ) {
        this.listRepository = listRepository;
        this.itemRepository = itemRepository;
        this.clock = clock;
    }

    public record Input(
            UUID listId,
            UUID itemId,
            String name,
            BigDecimal quantity,
            ShoppingItemUnit unit,
            String section,
            BigDecimal unitPrice,
            String notes
    ) {
    }

    public ShoppingListReadModelPort.ShoppingListItemOutput execute(Input input) {
        ShoppingList list = listRepository.findById(input.listId())
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + input.listId()));
        list.ensureActiveForMutation();

        ShoppingListItem item = itemRepository.findByIdAndListId(input.itemId(), input.listId())
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingListItem not found: " + input.itemId()));

        Instant now = clock.instant();
        item.update(
                input.name(),
                input.quantity(),
                input.unit(),
                input.section(),
                input.unitPrice(),
                input.notes(),
                now
        );
        ShoppingListItem saved = itemRepository.save(item);
        list.touch(now);
        listRepository.save(list);
        return ShoppingListReadModelPort.ShoppingListItemOutput.fromDomain(saved);
    }
}
