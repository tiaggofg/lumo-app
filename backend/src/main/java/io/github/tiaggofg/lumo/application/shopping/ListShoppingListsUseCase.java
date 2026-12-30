package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Query;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListStatus;
import jakarta.inject.Inject;

import java.util.List;

@Query
public class ListShoppingListsUseCase {

    private final ShoppingListReadModelPort readModelPort;

    @Inject
    public ListShoppingListsUseCase(ShoppingListReadModelPort readModelPort) {
        this.readModelPort = readModelPort;
    }

    public List<ShoppingListReadModelPort.ShoppingListSummaryOutput> execute(ShoppingListStatus status) {
        return readModelPort.findAllByStatus(status);
    }
}
