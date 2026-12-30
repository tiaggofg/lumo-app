package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;

@Command
public class CreateShoppingListUseCase {

    private static final BigDecimal ZERO_BRL = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final ShoppingListRepository listRepository;
    private final Clock clock;

    @Inject
    public CreateShoppingListUseCase(ShoppingListRepository listRepository, Clock clock) {
        this.listRepository = listRepository;
        this.clock = clock;
    }

    public ShoppingListReadModelPort.ShoppingListSummaryOutput execute(String title, String notes) {
        ShoppingList saved = listRepository.save(ShoppingList.create(title, notes, clock.instant()));
        return new ShoppingListReadModelPort.ShoppingListSummaryOutput(
                saved.getId(),
                saved.getTitle(),
                saved.getNotes(),
                saved.getStatus(),
                0L,
                0L,
                0L,
                ZERO_BRL,
                ZERO_BRL,
                saved.getCompletedAt(),
                saved.getCreatedAt(),
                saved.getUpdatedAt()
        );
    }
}
