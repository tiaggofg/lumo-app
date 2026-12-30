package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.inject.Inject;

import java.time.Clock;
import java.util.UUID;

@Command
public class CompleteShoppingListUseCase {

    private final ShoppingListRepository listRepository;
    private final ShoppingListReadModelPort readModelPort;
    private final Clock clock;

    @Inject
    public CompleteShoppingListUseCase(
            ShoppingListRepository listRepository,
            ShoppingListReadModelPort readModelPort,
            Clock clock
    ) {
        this.listRepository = listRepository;
        this.readModelPort = readModelPort;
        this.clock = clock;
    }

    public ShoppingListReadModelPort.ShoppingListSummaryOutput execute(UUID id) {
        ShoppingList list = listRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + id));
        list.complete(clock.instant());
        ShoppingList saved = listRepository.save(list);
        return readModelPort.findSummaryById(saved.getId())
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + saved.getId()));
    }
}
