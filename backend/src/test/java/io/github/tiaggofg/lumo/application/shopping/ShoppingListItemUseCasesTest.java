package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort.ShoppingListItemOutput;
import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort.ShoppingListSummaryOutput;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingItemUnit;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItem;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShoppingListItemUseCasesTest {

    private static final Instant T0 = Instant.parse("2026-12-30T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-30T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(T1, ZoneOffset.UTC);

    @Test
    void shouldAddItemWithDefaultsAndTouchList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Mercado");

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(itemRepo.save(any(ShoppingListItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));

        AddShoppingListItemUseCase useCase = new AddShoppingListItemUseCase(listRepo, itemRepo, FIXED_CLOCK);
        ShoppingListItemOutput output = useCase.execute(new AddShoppingListItemUseCase.Input(
                active.getId(), "Banana", null, null, null, null, null));

        assertThat(output.name()).isEqualTo("Banana");
        assertThat(output.quantity()).isEqualByComparingTo("1");
        assertThat(output.unit()).isEqualTo(ShoppingItemUnit.UN);
        assertThat(output.section()).isNull();
        assertThat(output.unitPrice()).isNull();
        assertThat(output.subtotal()).isNull();
        assertThat(output.purchased()).isFalse();
        assertThat(active.getUpdatedAt()).isEqualTo(T1);
        verify(listRepo).save(active);
    }

    @Test
    void shouldRejectAddWhenListMissingOrCompleted() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        UUID missingId = UUID.randomUUID();
        ShoppingList completed = completedList("Fechada");

        when(listRepo.findById(missingId)).thenReturn(Optional.empty());
        when(listRepo.findById(completed.getId())).thenReturn(Optional.of(completed));

        AddShoppingListItemUseCase useCase = new AddShoppingListItemUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(new AddShoppingListItemUseCase.Input(
                missingId, "Arroz", null, null, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(new AddShoppingListItemUseCase.Input(
                completed.getId(), "Arroz", null, null, null, null, null)))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(itemRepo, never()).save(any());
    }

    @Test
    void shouldUpdateItemComputeSubtotalAndTouchList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Mercado");
        ShoppingListItem item = existingItem(active.getId(), "Queijo", false, null);

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(itemRepo.findByIdAndListId(item.getId(), active.getId())).thenReturn(Optional.of(item));
        when(itemRepo.save(any(ShoppingListItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateShoppingListItemUseCase useCase = new UpdateShoppingListItemUseCase(listRepo, itemRepo, FIXED_CLOCK);
        ShoppingListItemOutput output = useCase.execute(new UpdateShoppingListItemUseCase.Input(
                active.getId(), item.getId(), "Queijo Minas", new BigDecimal("0.333"),
                ShoppingItemUnit.KG, "  Laticínios  ", new BigDecimal("29.90"), "fresco"));

        assertThat(output.name()).isEqualTo("Queijo Minas");
        assertThat(output.quantity()).isEqualByComparingTo("0.333");
        assertThat(output.unit()).isEqualTo(ShoppingItemUnit.KG);
        assertThat(output.section()).isEqualTo("Laticínios");
        assertThat(output.subtotal()).isEqualByComparingTo("9.96");
        assertThat(active.getUpdatedAt()).isEqualTo(T1);
        verify(listRepo).save(active);
    }

    @Test
    void shouldRejectUpdateWhenItemBelongsToAnotherListOrListCompleted() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Ativa");
        ShoppingList completed = completedList("Fechada");
        UUID wrongItemId = UUID.randomUUID();

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(listRepo.findById(completed.getId())).thenReturn(Optional.of(completed));
        when(itemRepo.findByIdAndListId(wrongItemId, active.getId())).thenReturn(Optional.empty());

        UpdateShoppingListItemUseCase useCase = new UpdateShoppingListItemUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(new UpdateShoppingListItemUseCase.Input(
                active.getId(), wrongItemId, "Item", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(new UpdateShoppingListItemUseCase.Input(
                completed.getId(), wrongItemId, "Item", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, null)))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(itemRepo, never()).save(any());
    }

    @Test
    void shouldDeleteItemFromActiveListAndTouchList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Mercado");
        ShoppingListItem item = existingItem(active.getId(), "Leite", false, null);

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(itemRepo.findByIdAndListId(item.getId(), active.getId())).thenReturn(Optional.of(item));
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));

        DeleteShoppingListItemUseCase useCase = new DeleteShoppingListItemUseCase(listRepo, itemRepo, FIXED_CLOCK);
        useCase.execute(active.getId(), item.getId());

        verify(itemRepo).deleteById(item.getId());
        assertThat(active.getUpdatedAt()).isEqualTo(T1);
        verify(listRepo).save(active);
    }

    @Test
    void shouldRejectDeleteWhenMissingItemOrCompletedList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Ativa");
        ShoppingList completed = completedList("Fechada");
        UUID itemId = UUID.randomUUID();

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(listRepo.findById(completed.getId())).thenReturn(Optional.of(completed));
        when(itemRepo.findByIdAndListId(itemId, active.getId())).thenReturn(Optional.empty());

        DeleteShoppingListItemUseCase useCase = new DeleteShoppingListItemUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(active.getId(), itemId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(completed.getId(), itemId))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(itemRepo, never()).deleteById(any());
    }

    @Test
    void shouldIdempotentlySetItemPurchasedAndTouchList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Mercado");
        ShoppingListItem item = existingItem(active.getId(), "Pão", false, new BigDecimal("8.50"));

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(itemRepo.findByIdAndListId(item.getId(), active.getId())).thenReturn(Optional.of(item));
        when(itemRepo.save(any(ShoppingListItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));

        SetShoppingListItemPurchasedUseCase useCase =
                new SetShoppingListItemPurchasedUseCase(listRepo, itemRepo, FIXED_CLOCK);

        ShoppingListItemOutput first = useCase.execute(active.getId(), item.getId(), true);
        ShoppingListItemOutput second = useCase.execute(active.getId(), item.getId(), true);

        assertThat(first.purchased()).isTrue();
        assertThat(second.purchased()).isTrue();
        assertThat(active.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectSetPurchasedWhenWrongListOrCompleted() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Ativa");
        ShoppingList completed = completedList("Fechada");
        UUID itemId = UUID.randomUUID();

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(listRepo.findById(completed.getId())).thenReturn(Optional.of(completed));
        when(itemRepo.findByIdAndListId(itemId, active.getId())).thenReturn(Optional.empty());

        SetShoppingListItemPurchasedUseCase useCase =
                new SetShoppingListItemPurchasedUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(active.getId(), itemId, true))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(completed.getId(), itemId, true))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(itemRepo, never()).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldDuplicateCompletedListKeepingPricesAndResettingPurchased() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);

        ShoppingList source = ShoppingList.reconstitute(
                UUID.randomUUID(), "Mensal", "Obs da lista", ShoppingListStatus.COMPLETED, T0, T0, T0);
        ShoppingListItem item = existingItem(source.getId(), "Café", true, new BigDecimal("19.90"));

        when(listRepo.findById(source.getId())).thenReturn(Optional.of(source));
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(itemRepo.findAllByListIdOrdered(source.getId())).thenReturn(List.of(item));
        when(itemRepo.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(readModel.findSummaryById(any(UUID.class))).thenAnswer(inv ->
                Optional.of(summary(inv.getArgument(0), "Mensal (cópia)")));

        DuplicateShoppingListUseCase useCase =
                new DuplicateShoppingListUseCase(listRepo, itemRepo, readModel, FIXED_CLOCK);
        ShoppingListSummaryOutput result = useCase.execute(source.getId(), "Mensal (cópia)", true);

        ArgumentCaptor<ShoppingList> listCaptor = ArgumentCaptor.forClass(ShoppingList.class);
        verify(listRepo).save(listCaptor.capture());
        assertThat(listCaptor.getValue().getStatus()).isEqualTo(ShoppingListStatus.ACTIVE);
        assertThat(listCaptor.getValue().getNotes()).isEqualTo("Obs da lista");
        assertThat(result.id()).isEqualTo(listCaptor.getValue().getId());

        ArgumentCaptor<List<ShoppingListItem>> itemsCaptor = ArgumentCaptor.forClass(List.class);
        verify(itemRepo).saveAll(itemsCaptor.capture());
        assertThat(itemsCaptor.getValue()).hasSize(1);
        ShoppingListItem copy = itemsCaptor.getValue().getFirst();
        assertThat(copy.getShoppingListId()).isEqualTo(listCaptor.getValue().getId());
        assertThat(copy.isPurchased()).isFalse();
        assertThat(copy.getUnitPrice()).isEqualByComparingTo("19.90");
        assertThat(copy.getSection()).isEqualTo("Mercearia");
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldDuplicateActiveListWithoutPricesAndHandleEmptyList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);

        ShoppingList active = activeList("Semanal");
        ShoppingList empty = activeList("Vazia");
        ShoppingListItem item = existingItem(active.getId(), "Açúcar", true, new BigDecimal("5.50"));

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(listRepo.findById(empty.getId())).thenReturn(Optional.of(empty));
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(itemRepo.findAllByListIdOrdered(active.getId())).thenReturn(List.of(item));
        when(itemRepo.findAllByListIdOrdered(empty.getId())).thenReturn(List.of());
        when(itemRepo.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(readModel.findSummaryById(any(UUID.class))).thenAnswer(inv ->
                Optional.of(summary(inv.getArgument(0), "Cópia")));

        DuplicateShoppingListUseCase useCase =
                new DuplicateShoppingListUseCase(listRepo, itemRepo, readModel, FIXED_CLOCK);

        useCase.execute(active.getId(), "Semanal (cópia)", false);
        ArgumentCaptor<List<ShoppingListItem>> itemsCaptor = ArgumentCaptor.forClass(List.class);
        verify(itemRepo).saveAll(itemsCaptor.capture());
        assertThat(itemsCaptor.getValue().getFirst().getUnitPrice()).isNull();
        assertThat(itemsCaptor.getValue().getFirst().isPurchased()).isFalse();

        ShoppingListSummaryOutput emptyCopy = useCase.execute(empty.getId(), "Vazia (cópia)", true);
        assertThat(emptyCopy).isNotNull();
        verify(itemRepo).saveAll(anyList());
    }

    @Test
    void shouldRejectDuplicateWhenSourceMissing() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        UUID missingId = UUID.randomUUID();
        when(listRepo.findById(missingId)).thenReturn(Optional.empty());

        DuplicateShoppingListUseCase useCase =
                new DuplicateShoppingListUseCase(listRepo, itemRepo, readModel, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(missingId, "Cópia", true))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldClearPurchasedItemsIdempotentlyAndTouchList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Mercado");

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(itemRepo.deletePurchasedByListId(active.getId())).thenReturn(3, 0);
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));

        ClearPurchasedItemsUseCase useCase = new ClearPurchasedItemsUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThat(useCase.execute(active.getId())).isEqualTo(3);
        assertThat(useCase.execute(active.getId())).isZero();
        assertThat(active.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectClearPurchasedWhenMissingOrCompleted() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        UUID missingId = UUID.randomUUID();
        ShoppingList completed = completedList("Fechada");

        when(listRepo.findById(missingId)).thenReturn(Optional.empty());
        when(listRepo.findById(completed.getId())).thenReturn(Optional.of(completed));

        ClearPurchasedItemsUseCase useCase = new ClearPurchasedItemsUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(completed.getId()))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(itemRepo, never()).deletePurchasedByListId(any());
    }

    @Test
    void shouldUncheckAllItemsIdempotentlyAndTouchList() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        ShoppingList active = activeList("Mercado");

        when(listRepo.findById(active.getId())).thenReturn(Optional.of(active));
        when(itemRepo.uncheckAllByListId(active.getId(), T1)).thenReturn(2, 0);
        when(listRepo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));

        UncheckAllItemsUseCase useCase = new UncheckAllItemsUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThat(useCase.execute(active.getId())).isEqualTo(2);
        assertThat(useCase.execute(active.getId())).isZero();
        assertThat(active.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectUncheckAllWhenMissingOrCompleted() {
        ShoppingListRepository listRepo = mock(ShoppingListRepository.class);
        ShoppingListItemRepository itemRepo = mock(ShoppingListItemRepository.class);
        UUID missingId = UUID.randomUUID();
        ShoppingList completed = completedList("Fechada");

        when(listRepo.findById(missingId)).thenReturn(Optional.empty());
        when(listRepo.findById(completed.getId())).thenReturn(Optional.of(completed));

        UncheckAllItemsUseCase useCase = new UncheckAllItemsUseCase(listRepo, itemRepo, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(completed.getId()))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(itemRepo, never()).uncheckAllByListId(any(), any());
    }

    private static ShoppingList activeList(String title) {
        return ShoppingList.reconstitute(
                UUID.randomUUID(), title, null, ShoppingListStatus.ACTIVE, null, T0, T0);
    }

    private static ShoppingList completedList(String title) {
        return ShoppingList.reconstitute(
                UUID.randomUUID(), title, null, ShoppingListStatus.COMPLETED, T0, T0, T0);
    }

    private static ShoppingListItem existingItem(UUID listId, String name, boolean purchased, BigDecimal unitPrice) {
        return ShoppingListItem.reconstitute(
                UUID.randomUUID(), listId, name, BigDecimal.ONE, ShoppingItemUnit.UN,
                "Mercearia", unitPrice, purchased, "obs", T0, T0);
    }

    private static ShoppingListSummaryOutput summary(UUID id, String title) {
        return new ShoppingListSummaryOutput(
                id, title, null, ShoppingListStatus.ACTIVE,
                0L, 0L, 0L, new BigDecimal("0.00"), new BigDecimal("0.00"),
                null, T1, T1
        );
    }
}
