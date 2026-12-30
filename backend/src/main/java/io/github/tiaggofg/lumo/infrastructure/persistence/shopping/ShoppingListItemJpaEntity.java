package io.github.tiaggofg.lumo.infrastructure.persistence.shopping;

import io.github.tiaggofg.lumo.domain.shopping.ShoppingItemUnit;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shopping_list_items")
public class ShoppingListItemJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "shopping_list_id", nullable = false)
    private UUID shoppingListId;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "quantity", nullable = false, precision = 8, scale = 3)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit", nullable = false, length = 16)
    private ShoppingItemUnit unit;

    @Column(name = "section", length = 60)
    private String section;

    @Column(name = "unit_price", precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "purchased", nullable = false)
    private boolean purchased;

    @Column(name = "notes", length = 300)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ShoppingListItemJpaEntity() {
    }

    public static ShoppingListItemJpaEntity fromDomain(ShoppingListItem item) {
        ShoppingListItemJpaEntity entity = new ShoppingListItemJpaEntity();
        entity.id = item.getId();
        entity.shoppingListId = item.getShoppingListId();
        entity.name = item.getName();
        entity.quantity = item.getQuantity();
        entity.unit = item.getUnit();
        entity.section = item.getSection();
        entity.unitPrice = item.getUnitPrice();
        entity.purchased = item.isPurchased();
        entity.notes = item.getNotes();
        entity.createdAt = item.getCreatedAt();
        entity.updatedAt = item.getUpdatedAt();
        return entity;
    }

    public ShoppingListItem toDomain() {
        return ShoppingListItem.reconstitute(
                id,
                shoppingListId,
                name,
                quantity,
                unit,
                section,
                unitPrice,
                purchased,
                notes,
                createdAt,
                updatedAt
        );
    }

    public UUID getId() {
        return id;
    }
}
