package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Query;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.inject.Inject;

import java.util.UUID;

@Query
public class GetShoppingListDetailUseCase {

    private final ShoppingListReadModelPort readModelPort;

    @Inject
    public GetShoppingListDetailUseCase(ShoppingListReadModelPort readModelPort) {
        this.readModelPort = readModelPort;
    }

    public ShoppingListReadModelPort.ShoppingListDetailOutput execute(UUID id) {
        return readModelPort.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("ShoppingList not found: " + id));
    }
}
