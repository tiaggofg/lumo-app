package io.github.tiaggofg.lumo.domain.shopping;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShoppingListItemTest {

    private static final UUID LIST_ID = UUID.randomUUID();
    private static final Instant T1 = Instant.parse("2026-12-30T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-30T11:00:00Z");

    @Test
    void shouldApplyQuickAddDefaultsWhenOptionalFieldsAreNull() {
        ShoppingListItem item = ShoppingListItem.create(
                LIST_ID, "  Café em grãos  ", null, null, "   ", null, "  ", T1
        );

        assertThat(item.getId()).isNotNull();
        assertThat(item.getShoppingListId()).isEqualTo(LIST_ID);
        assertThat(item.getName()).isEqualTo("Café em grãos");
        assertThat(item.getQuantity()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(item.getUnit()).isEqualTo(ShoppingItemUnit.UN);
        assertThat(item.getSection()).isNull();
        assertThat(item.getUnitPrice()).isNull();
        assertThat(item.getNotes()).isNull();
        assertThat(item.isPurchased()).isFalse();
        assertThat(item.subtotal()).isNull();
        assertThat(item.getCreatedAt()).isEqualTo(T1);
        assertThat(item.getUpdatedAt()).isEqualTo(T1);
    }

    @ParameterizedTest
    @EnumSource(ShoppingItemUnit.class)
    void shouldSupportAllTenUnitsAndParseCaseInsensitively(ShoppingItemUnit unit) {
        assertThat(ShoppingItemUnit.values()).hasSize(10);
        assertThat(ShoppingItemUnit.parse(" " + unit.name().toLowerCase() + " ")).isEqualTo(unit);
    }

    @Test
    void shouldRejectInvalidOrBlankUnit() {
        assertThatThrownBy(() -> ShoppingItemUnit.parse("BOX"))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("unit");

        assertThatThrownBy(() -> ShoppingItemUnit.parse("  "))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("unit");
    }

    @Test
    void shouldComputeSubtotalWithHalfUpRoundingForDecimalQuantities() {
        ShoppingListItem cheese = ShoppingListItem.create(
                LIST_ID, "Queijo", new BigDecimal("0.333"), ShoppingItemUnit.KG,
                "Laticínios e Frios", new BigDecimal("29.90"), null, T1
        );
        ShoppingListItem meat = ShoppingListItem.create(
                LIST_ID, "Picanha", new BigDecimal("0.5"), ShoppingItemUnit.KG,
                "Açougue", new BigDecimal("39.90"), null, T1
        );
        ShoppingListItem free = ShoppingListItem.create(
                LIST_ID, "Sacola", BigDecimal.ONE, ShoppingItemUnit.UN,
                null, BigDecimal.ZERO, null, T1
        );
        // Exact .xx5 ties distinguish HALF_UP from HALF_EVEN (0.025 -> 0.03, 1.005 -> 1.01)
        ShoppingListItem tieEven = ShoppingListItem.create(
                LIST_ID, "Granel", new BigDecimal("2.500"), ShoppingItemUnit.KG,
                null, new BigDecimal("0.01"), null, T1
        );
        ShoppingListItem tieOne = ShoppingListItem.create(
                LIST_ID, "Unidade", new BigDecimal("1.005"), ShoppingItemUnit.KG,
                null, new BigDecimal("1.00"), null, T1
        );

        assertThat(cheese.subtotal().amount()).isEqualTo(new BigDecimal("9.96"));
        assertThat(meat.subtotal().amount()).isEqualTo(new BigDecimal("19.95"));
        assertThat(free.subtotal().amount()).isEqualTo(new BigDecimal("0.00"));
        assertThat(tieEven.subtotal().amount()).isEqualTo(new BigDecimal("0.03"));
        assertThat(tieOne.subtotal().amount()).isEqualTo(new BigDecimal("1.01"));
    }

    @Test
    void shouldRejectInvalidNameAndOversizedSectionOrNotes() {
        assertThatThrownBy(() -> ShoppingListItem.create(LIST_ID, "  ", null, null, null, null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("name");

        assertThatThrownBy(() -> ShoppingListItem.create(LIST_ID, "X".repeat(161), null, null, null, null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("name");

        assertThatThrownBy(() -> ShoppingListItem.create(LIST_ID, "Lâmpada", null, null, "S".repeat(61), null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("section");

        assertThatThrownBy(() -> ShoppingListItem.create(LIST_ID, "Lâmpada", null, null, null, null, "N".repeat(301), T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("notes");
    }

    @Test
    void shouldRejectOutOfBoundsOrOverScaledQuantity() {
        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Arroz", BigDecimal.ZERO, ShoppingItemUnit.KG, null, null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("quantity");

        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Arroz", new BigDecimal("-1"), ShoppingItemUnit.KG, null, null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("quantity");

        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Arroz", new BigDecimal("100000"), ShoppingItemUnit.KG, null, null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("quantity");

        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Arroz", new BigDecimal("1.2345"), ShoppingItemUnit.KG, null, null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("quantity");
    }

    @Test
    void shouldAcceptMaxBoundsForQuantityAndUnitPriceAndRejectInvalidPrice() {
        ShoppingListItem maxItem = ShoppingListItem.create(
                LIST_ID, "N".repeat(160), new BigDecimal("99999.999"), ShoppingItemUnit.M,
                "S".repeat(60), new BigDecimal("99999999.99"), "O".repeat(300), T1
        );
        assertThat(maxItem.getQuantity()).isEqualTo(new BigDecimal("99999.999"));
        assertThat(maxItem.getUnitPrice()).isEqualTo(new BigDecimal("99999999.99"));
        assertThat(maxItem.getSection()).hasSize(60);
        assertThat(maxItem.getNotes()).hasSize(300);

        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Item", BigDecimal.ONE, ShoppingItemUnit.UN, null, new BigDecimal("-0.01"), null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("unitPrice");

        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Item", BigDecimal.ONE, ShoppingItemUnit.UN, null, new BigDecimal("100000000.00"), null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("unitPrice");

        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Item", BigDecimal.ONE, ShoppingItemUnit.UN, null, new BigDecimal("1.235"), null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("unitPrice");

        assertThatThrownBy(() -> ShoppingListItem.create(
                LIST_ID, "Item", BigDecimal.ONE, ShoppingItemUnit.UN, null, new BigDecimal("0.004"), null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("unitPrice");
    }

    @Test
    void shouldNormalizeIntegerTenQuantityWithoutScientificNotation() {
        ShoppingListItem item = ShoppingListItem.create(
                LIST_ID, "Banana", new BigDecimal("10.000"), ShoppingItemUnit.UN, null, null, null, T1
        );

        assertThat(item.getQuantity().toPlainString()).isEqualTo("10");
        assertThat(item.getQuantity().scale()).isZero();
    }

    @Test
    void shouldUpdateFieldsWhilePreservingPurchasedFlagAndIdentity() {
        ShoppingListItem item = ShoppingListItem.create(
                LIST_ID, "Leite", BigDecimal.ONE, ShoppingItemUnit.L, "Bebidas", new BigDecimal("5.50"), null, T1
        );
        item.markPurchased(true, T1);

        item.update("Leite integral", new BigDecimal("2"), ShoppingItemUnit.CX, "  ", new BigDecimal("6.25"), "Sem lactose", T2);

        assertThat(item.isPurchased()).isTrue();
        assertThat(item.getName()).isEqualTo("Leite integral");
        assertThat(item.getQuantity()).isEqualByComparingTo("2");
        assertThat(item.getUnit()).isEqualTo(ShoppingItemUnit.CX);
        assertThat(item.getSection()).isNull();
        assertThat(item.getUnitPrice()).isEqualTo(new BigDecimal("6.25"));
        assertThat(item.subtotal().amount()).isEqualTo(new BigDecimal("12.50"));
        assertThat(item.getNotes()).isEqualTo("Sem lactose");
        assertThat(item.getCreatedAt()).isEqualTo(T1);
        assertThat(item.getUpdatedAt()).isEqualTo(T2);
    }

    @Test
    void shouldMarkPurchasedIdempotentlyAndRequireNonNullValuesOnUpdate() {
        ShoppingListItem item = ShoppingListItem.create(LIST_ID, "Pão", null, null, null, null, null, T1);

        item.markPurchased(true, T2);
        assertThat(item.isPurchased()).isTrue();
        item.markPurchased(true, T2);
        assertThat(item.isPurchased()).isTrue();
        item.markPurchased(false, T2);
        assertThat(item.isPurchased()).isFalse();

        assertThatThrownBy(() -> item.update("Pão", null, ShoppingItemUnit.UN, null, null, null, T2))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("quantity");

        assertThatThrownBy(() -> item.update("Pão", BigDecimal.ONE, null, null, null, null, T2))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("unit");
    }

    @Test
    void shouldDuplicateForTargetListUncheckedWithOrWithoutPrices() {
        UUID targetListId = UUID.randomUUID();
        ShoppingListItem source = ShoppingListItem.create(
                LIST_ID, "Abajur", new BigDecimal("2"), ShoppingItemUnit.PAR,
                "Quarto", new BigDecimal("129.90"), "Luz quente", T1
        );
        source.markPurchased(true, T1);

        ShoppingListItem copyWithPrice = source.duplicateFor(targetListId, true, T2);
        assertThat(copyWithPrice.getId()).isNotEqualTo(source.getId());
        assertThat(copyWithPrice.getShoppingListId()).isEqualTo(targetListId);
        assertThat(copyWithPrice.isPurchased()).isFalse();
        assertThat(copyWithPrice.getName()).isEqualTo("Abajur");
        assertThat(copyWithPrice.getQuantity()).isEqualByComparingTo("2");
        assertThat(copyWithPrice.getUnit()).isEqualTo(ShoppingItemUnit.PAR);
        assertThat(copyWithPrice.getSection()).isEqualTo("Quarto");
        assertThat(copyWithPrice.getUnitPrice()).isEqualTo(new BigDecimal("129.90"));
        assertThat(copyWithPrice.getNotes()).isEqualTo("Luz quente");
        assertThat(copyWithPrice.getCreatedAt()).isEqualTo(T2);
        assertThat(copyWithPrice.getUpdatedAt()).isEqualTo(T2);

        ShoppingListItem copyWithoutPrice = source.duplicateFor(targetListId, false, T2);
        assertThat(copyWithoutPrice.getUnitPrice()).isNull();
        assertThat(copyWithoutPrice.subtotal()).isNull();
        assertThat(copyWithoutPrice.isPurchased()).isFalse();
        assertThat(copyWithoutPrice.getSection()).isEqualTo("Quarto");
        assertThat(copyWithoutPrice.getNotes()).isEqualTo("Luz quente");
    }
}
