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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Command
public class DuplicateShoppingListUseCase {

    private final ShoppingListRepository listRepository;
    private final ShoppingListItemRepository itemRepository;
    private final ShoppingListReadModelPort readModelPort;
    private final Clock clock;

    @Inject
    public DuplicateShoppingListUseCase(
            ShoppingListRepository listRepository,
            ShoppingListItemRepository itemRepository,
            ShoppingListReadModelPort readModelPort,
            Clock clock
    ) {
        this.listRepository = listRepository;
        this.itemRepository = itemRepository;
        this.readModelPort = readModelPort;
        this.clock = clock;
    }

    public ShoppingListReadModelPort.ShoppingListSummaryOutput execute(
            UUID sourceListId,
            String title,
            boolean keepPrices
    ) {
        ShoppingList source = listRepository.findById(sourceListId)
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + sourceListId));

        Instant now = clock.instant();
        ShoppingList savedCopy = listRepository.save(ShoppingList.create(title, source.getNotes(), now));

        List<ShoppingListItem> sourceItems = itemRepository.findAllByListIdOrdered(sourceListId);
        if (!sourceItems.isEmpty()) {
            List<ShoppingListItem> copies = new ArrayList<>(sourceItems.size());
            for (int i = 0; i < sourceItems.size(); i++) {
                // Step by 1µs (PostgreSQL TIMESTAMPTZ precision) so ORDER BY created_at, id preserves source order.
                copies.add(sourceItems.get(i).duplicateFor(savedCopy.getId(), keepPrices, now.plus(i, ChronoUnit.MICROS)));
            }
            itemRepository.saveAll(copies);
        }

        return readModelPort.findSummaryById(savedCopy.getId())
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + savedCopy.getId()));
    }
}
