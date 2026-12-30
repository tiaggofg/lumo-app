package io.github.tiaggofg.lumo.domain.shopping;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.Money;
import io.github.tiaggofg.lumo.domain.stereotype.AggregateRoot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class ShoppingListItem implements AggregateRoot<UUID> {

    public static final int MAX_NAME_LENGTH = 160;
    public static final int MAX_SECTION_LENGTH = 60;
    public static final int MAX_NOTES_LENGTH = 300;
    public static final int MAX_QUANTITY_SCALE = 3;
    public static final BigDecimal MAX_QUANTITY = new BigDecimal("99999.999");
    public static final BigDecimal MAX_UNIT_PRICE = new BigDecimal("99999999.99");
    private static final String NOW_REQUIRED = "now must not be null";
    private static final String FIELD_QUANTITY = "quantity";
    private static final String FIELD_UNIT_PRICE = "unitPrice";

    private final UUID id;
    private final UUID shoppingListId;
    private String name;
    private BigDecimal quantity;
    private ShoppingItemUnit unit;
    private String section;
    private BigDecimal unitPrice;
    private boolean purchased;
    private String notes;
    private final Instant createdAt;
    private Instant updatedAt;

    private ShoppingListItem(
            UUID id,
            UUID shoppingListId,
            String name,
            BigDecimal quantity,
            ShoppingItemUnit unit,
            String section,
            BigDecimal unitPrice,
            boolean purchased,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        if (shoppingListId == null) {
            throw new DomainValidationException("shoppingListId", "Shopping list id is required.");
        }
        this.shoppingListId = shoppingListId;
        this.name = validateName(name);
        this.quantity = validateQuantity(quantity);
        if (unit == null) {
            throw new DomainValidationException("unit", "Shopping item unit is required.");
        }
        this.unit = unit;
        this.section = normalizeOptionalText(section, MAX_SECTION_LENGTH, "section", "Item section");
        this.unitPrice = validateUnitPrice(unitPrice);
        this.purchased = purchased;
        this.notes = normalizeOptionalText(notes, MAX_NOTES_LENGTH, "notes", "Item notes");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static ShoppingListItem create(
            UUID shoppingListId,
            String name,
            BigDecimal quantity,
            ShoppingItemUnit unit,
            String section,
            BigDecimal unitPrice,
            String notes,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, NOW_REQUIRED);
        return new ShoppingListItem(
                UUID.randomUUID(),
                shoppingListId,
                name,
                quantity == null ? BigDecimal.ONE : quantity,
                unit == null ? ShoppingItemUnit.UN : unit,
                section,
                unitPrice,
                false,
                notes,
                timestamp,
                timestamp
        );
    }

    public static ShoppingListItem reconstitute(
            UUID id,
            UUID shoppingListId,
            String name,
            BigDecimal quantity,
            ShoppingItemUnit unit,
            String section,
            BigDecimal unitPrice,
            boolean purchased,
            String notes,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new ShoppingListItem(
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

    public ShoppingListItem update(
            String name,
            BigDecimal quantity,
            ShoppingItemUnit unit,
            String section,
            BigDecimal unitPrice,
            String notes,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, NOW_REQUIRED);
        this.name = validateName(name);
        this.quantity = validateQuantity(quantity);
        if (unit == null) {
            throw new DomainValidationException("unit", "Shopping item unit is required.");
        }
        this.unit = unit;
        this.section = normalizeOptionalText(section, MAX_SECTION_LENGTH, "section", "Item section");
        this.unitPrice = validateUnitPrice(unitPrice);
        this.notes = normalizeOptionalText(notes, MAX_NOTES_LENGTH, "notes", "Item notes");
        this.updatedAt = timestamp;
        return this;
    }

    public ShoppingListItem markPurchased(boolean purchased, Instant now) {
        this.purchased = purchased;
        this.updatedAt = Objects.requireNonNull(now, NOW_REQUIRED);
        return this;
    }

    public Money subtotal() {
        if (this.unitPrice == null) {
            return null;
        }
        return Money.of(this.quantity.multiply(this.unitPrice));
    }

    public ShoppingListItem duplicateFor(UUID targetListId, boolean keepPrices, Instant now) {
        Instant timestamp = Objects.requireNonNull(now, NOW_REQUIRED);
        return new ShoppingListItem(
                UUID.randomUUID(),
                targetListId,
                this.name,
                this.quantity,
                this.unit,
                this.section,
                keepPrices ? this.unitPrice : null,
                false,
                this.notes,
                timestamp,
                timestamp
        );
    }

    private static String validateName(String value) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException("name", "Shopping item name must not be blank.");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new DomainValidationException(
                    "name",
                    "Shopping item name must not exceed " + MAX_NAME_LENGTH + " characters."
            );
        }
        return trimmed;
    }

    private static BigDecimal validateQuantity(BigDecimal value) {
        if (value == null) {
            throw new DomainValidationException(FIELD_QUANTITY, "Item quantity is required.");
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0 || value.compareTo(MAX_QUANTITY) > 0) {
            throw new DomainValidationException(
                    FIELD_QUANTITY,
                    "Item quantity must be greater than 0 and at most 99999.999."
            );
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > MAX_QUANTITY_SCALE) {
            throw new DomainValidationException(
                    FIELD_QUANTITY,
                    "Item quantity must have at most " + MAX_QUANTITY_SCALE + " decimal places."
            );
        }
        return stripped.scale() < 0 ? stripped.setScale(0, RoundingMode.UNNECESSARY) : stripped;
    }

    private static BigDecimal validateUnitPrice(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(MAX_UNIT_PRICE) > 0) {
            throw new DomainValidationException(
                    FIELD_UNIT_PRICE,
                    "Unit price must be between 0 and 99999999.99."
            );
        }
        if (value.stripTrailingZeros().scale() > Money.SCALE) {
            throw new DomainValidationException(
                    FIELD_UNIT_PRICE,
                    "Unit price must have at most " + Money.SCALE + " decimal places."
            );
        }
        return value.setScale(Money.SCALE, RoundingMode.UNNECESSARY);
    }

    private static String normalizeOptionalText(String value, int maxLength, String field, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new DomainValidationException(
                    field,
                    label + " must not exceed " + maxLength + " characters."
            );
        }
        return trimmed;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public UUID getShoppingListId() {
        return shoppingListId;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public ShoppingItemUnit getUnit() {
        return unit;
    }

    public String getSection() {
        return section;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public boolean isPurchased() {
        return purchased;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ShoppingListItem other)) {
            return false;
        }
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
