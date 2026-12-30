package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.inject.Inject;

import java.util.UUID;

@Command
public class DeleteShoppingListUseCase {

    private final ShoppingListRepository listRepository;

    @Inject
    public DeleteShoppingListUseCase(ShoppingListRepository listRepository) {
        this.listRepository = listRepository;
    }

    public void execute(UUID id) {
        if (listRepository.findById(id).isEmpty()) {
            throw new ResourceNotFoundException("ShoppingList not found: " + id);
        }
        listRepository.deleteById(id);
    }
}
