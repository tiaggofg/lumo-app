package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.domain.shopping.ShoppingItemUnit;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItem;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShoppingListReadModelPort {

    List<ShoppingListSummaryOutput> findAllByStatus(ShoppingListStatus status);

    Optional<ShoppingListSummaryOutput> findSummaryById(UUID id);

    Optional<ShoppingListDetailOutput> findDetailById(UUID id);

    record ShoppingListSummaryOutput(
            UUID id,
            String title,
            String notes,
            ShoppingListStatus status,
            long totalItemsCount,
            long purchasedItemsCount,
            long pricedItemsCount,
            BigDecimal cartTotal,
            BigDecimal estimatedTotal,
            Instant completedAt,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    record ShoppingListItemOutput(
            UUID id,
            UUID shoppingListId,
            String name,
            BigDecimal quantity,
            ShoppingItemUnit unit,
            String section,
            BigDecimal unitPrice,
            BigDecimal subtotal,
            boolean purchased,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static ShoppingListItemOutput fromDomain(ShoppingListItem item) {
            return new ShoppingListItemOutput(
                    item.getId(),
                    item.getShoppingListId(),
                    item.getName(),
                    item.getQuantity(),
                    item.getUnit(),
                    item.getSection(),
                    item.getUnitPrice(),
                    item.subtotal() == null ? null : item.subtotal().amount(),
                    item.isPurchased(),
                    item.getNotes(),
                    item.getCreatedAt(),
                    item.getUpdatedAt()
            );
        }
    }

    record ShoppingListDetailOutput(
            UUID id,
            String title,
            String notes,
            ShoppingListStatus status,
            long totalItemsCount,
            long purchasedItemsCount,
            long pricedItemsCount,
            BigDecimal cartTotal,
            BigDecimal estimatedTotal,
            Instant completedAt,
            Instant createdAt,
            Instant updatedAt,
            List<ShoppingListItemOutput> items
    ) {
    }
}
