package io.github.tiaggofg.lumo.domain.shopping;

import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShoppingListTest {

    private static final Instant T1 = Instant.parse("2026-12-30T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-30T11:00:00Z");
    private static final Instant T3 = Instant.parse("2026-12-30T12:00:00Z");

    @Test
    void shouldCreateActiveListTrimmingTitleAndNormalizingBlankNotes() {
        ShoppingList list = ShoppingList.create("  Mercado da Semana  ", "   ", T1);

        assertThat(list.getId()).isNotNull();
        assertThat(list.getTitle()).isEqualTo("Mercado da Semana");
        assertThat(list.getNotes()).isNull();
        assertThat(list.getStatus()).isEqualTo(ShoppingListStatus.ACTIVE);
        assertThat(list.getCompletedAt()).isNull();
        assertThat(list.getCreatedAt()).isEqualTo(T1);
        assertThat(list.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectBlankOrOversizedTitle() {
        String tooLongTitle = "A".repeat(121);

        assertThatThrownBy(() -> ShoppingList.create(null, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("title");

        assertThatThrownBy(() -> ShoppingList.create("   ", null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("title");

        assertThatThrownBy(() -> ShoppingList.create(tooLongTitle, null, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("title");
    }

    @Test
    void shouldAcceptMaxBoundsAndRejectOversizedNotes() {
        String maxTitle = "T".repeat(120);
        String maxNotes = "N".repeat(500);
        ShoppingList list = ShoppingList.create(maxTitle, maxNotes, T1);

        assertThat(list.getTitle()).hasSize(120);
        assertThat(list.getNotes()).hasSize(500);

        String tooLongNotes = "N".repeat(501);
        assertThatThrownBy(() -> ShoppingList.create("Viagem", tooLongNotes, T1))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("notes");
    }

    @Test
    void shouldUpdateActiveListMetadataAndUpdatedAt() {
        ShoppingList list = ShoppingList.create("Compras", "Inicial", T1);

        list.update("  Churrasco  ", "  Levar gelo  ", T2);

        assertThat(list.getTitle()).isEqualTo("Churrasco");
        assertThat(list.getNotes()).isEqualTo("Levar gelo");
        assertThat(list.getCreatedAt()).isEqualTo(T1);
        assertThat(list.getUpdatedAt()).isEqualTo(T2);
    }

    @Test
    void shouldCompleteActiveListAndBlockFurtherMutations() {
        ShoppingList list = ShoppingList.create("Farmácia", null, T1);

        list.complete(T2);

        assertThat(list.getStatus()).isEqualTo(ShoppingListStatus.COMPLETED);
        assertThat(list.getCompletedAt()).isEqualTo(T2);
        assertThat(list.getUpdatedAt()).isEqualTo(T2);

        assertThatThrownBy(list::ensureActiveForMutation)
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> list.update("Novo", null, T3))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> list.complete(T3))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldReopenCompletedListAndRejectReopenWhenAlreadyActive() {
        ShoppingList list = ShoppingList.create("Reforma", null, T1);

        assertThatThrownBy(() -> list.reopen(T2))
                .isInstanceOf(BusinessRuleViolationException.class);

        list.complete(T2);
        list.reopen(T3);

        assertThat(list.getStatus()).isEqualTo(ShoppingListStatus.ACTIVE);
        assertThat(list.getCompletedAt()).isNull();
        assertThat(list.getUpdatedAt()).isEqualTo(T3);
        list.ensureActiveForMutation();
    }

    @Test
    void shouldTouchUpdatedAtWithoutChangingStatusOrMetadata() {
        ShoppingList list = ShoppingList.create("Casa", "Notas", T1);

        list.touch(T2);

        assertThat(list.getTitle()).isEqualTo("Casa");
        assertThat(list.getNotes()).isEqualTo("Notas");
        assertThat(list.getCreatedAt()).isEqualTo(T1);
        assertThat(list.getUpdatedAt()).isEqualTo(T2);
    }

    @Test
    void shouldRejectInconsistentCompletedAtOnReconstitute() {
        UUID id = UUID.randomUUID();

        assertThatThrownBy(() -> ShoppingList.reconstitute(id, "Lista", null, ShoppingListStatus.ACTIVE, T2, T1, T2))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("completedAt");

        assertThatThrownBy(() -> ShoppingList.reconstitute(id, "Lista", null, ShoppingListStatus.COMPLETED, null, T1, T2))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("completedAt");
    }

    @Test
    void shouldParseStatusCaseInsensitivelyAndRejectInvalidValues() {
        assertThat(ShoppingListStatus.parse(" active ")).isEqualTo(ShoppingListStatus.ACTIVE);
        assertThat(ShoppingListStatus.parse("Completed")).isEqualTo(ShoppingListStatus.COMPLETED);

        assertThatThrownBy(() -> ShoppingListStatus.parse("ARCHIVED"))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("status");

        assertThatThrownBy(() -> ShoppingListStatus.parse("  "))
                .isInstanceOf(DomainValidationException.class)
                .extracting(ex -> ((DomainValidationException) ex).getField())
                .isEqualTo("status");
    }
}
