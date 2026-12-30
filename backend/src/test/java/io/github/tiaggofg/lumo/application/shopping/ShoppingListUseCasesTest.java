package io.github.tiaggofg.lumo.application.shopping;

import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort.ShoppingListDetailOutput;
import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort.ShoppingListSummaryOutput;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShoppingListUseCasesTest {

    private static final Instant T0 = Instant.parse("2026-12-30T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-30T11:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(T1, ZoneOffset.UTC);

    @Test
    void shouldListShoppingListsByStatusFilter() {
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        ShoppingListSummaryOutput summary = summary(UUID.randomUUID(), "Mercado", ShoppingListStatus.ACTIVE, null);
        when(readModel.findAllByStatus(ShoppingListStatus.ACTIVE)).thenReturn(List.of(summary));
        when(readModel.findAllByStatus(null)).thenReturn(List.of(summary));

        ListShoppingListsUseCase useCase = new ListShoppingListsUseCase(readModel);

        assertThat(useCase.execute(ShoppingListStatus.ACTIVE)).containsExactly(summary);
        assertThat(useCase.execute(null)).containsExactly(summary);
    }

    @Test
    void shouldGetShoppingListDetailAndThrow404WhenMissing() {
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        UUID id = UUID.randomUUID();
        ShoppingListDetailOutput detail = new ShoppingListDetailOutput(
                id, "Mercado", null, ShoppingListStatus.ACTIVE,
                0L, 0L, 0L, new BigDecimal("0.00"), new BigDecimal("0.00"),
                null, T0, T0, List.of()
        );
        when(readModel.findDetailById(id)).thenReturn(Optional.of(detail));
        when(readModel.findDetailById(any(UUID.class))).thenAnswer(inv ->
                id.equals(inv.getArgument(0)) ? Optional.of(detail) : Optional.empty());

        GetShoppingListDetailUseCase useCase = new GetShoppingListDetailUseCase(readModel);

        assertThat(useCase.execute(id)).isEqualTo(detail);
        assertThatThrownBy(() -> useCase.execute(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldCreateActiveListWithZeroedSummary() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        when(repo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateShoppingListUseCase useCase = new CreateShoppingListUseCase(repo, FIXED_CLOCK);
        ShoppingListSummaryOutput created = useCase.execute("  Mercado da Semana  ", "  Levar sacolas  ");

        assertThat(created.id()).isNotNull();
        assertThat(created.title()).isEqualTo("Mercado da Semana");
        assertThat(created.notes()).isEqualTo("Levar sacolas");
        assertThat(created.status()).isEqualTo(ShoppingListStatus.ACTIVE);
        assertThat(created.totalItemsCount()).isZero();
        assertThat(created.purchasedItemsCount()).isZero();
        assertThat(created.pricedItemsCount()).isZero();
        assertThat(created.cartTotal()).isEqualByComparingTo("0.00");
        assertThat(created.cartTotal().scale()).isEqualTo(2);
        assertThat(created.estimatedTotal()).isEqualByComparingTo("0.00");
        assertThat(created.estimatedTotal().scale()).isEqualTo(2);
        assertThat(created.completedAt()).isNull();
        assertThat(created.createdAt()).isEqualTo(T1);
        assertThat(created.updatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectInvalidTitleOnCreateWithoutSaving() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        CreateShoppingListUseCase useCase = new CreateShoppingListUseCase(repo, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute("   ", null))
                .isInstanceOf(DomainValidationException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void shouldUpdateActiveListAndReturnRefreshedSummary() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        ShoppingList list = ShoppingList.reconstitute(
                UUID.randomUUID(), "Antigo", "Obs", ShoppingListStatus.ACTIVE, null, T0, T0);
        ShoppingListSummaryOutput updated = summary(list.getId(), "Novo", ShoppingListStatus.ACTIVE, null);

        when(repo.findById(list.getId())).thenReturn(Optional.of(list));
        when(repo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(readModel.findSummaryById(list.getId())).thenReturn(Optional.of(updated));

        UpdateShoppingListUseCase useCase = new UpdateShoppingListUseCase(repo, readModel, FIXED_CLOCK);
        ShoppingListSummaryOutput result = useCase.execute(list.getId(), " Novo ", "  ");

        assertThat(result).isEqualTo(updated);
        ArgumentCaptor<ShoppingList> captor = ArgumentCaptor.forClass(ShoppingList.class);
        verify(repo).save(captor.capture());
        assertThat(captor.getValue().getTitle()).isEqualTo("Novo");
        assertThat(captor.getValue().getNotes()).isNull();
        assertThat(captor.getValue().getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectUpdateWhenMissingOrCompleted() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        UUID missingId = UUID.randomUUID();
        ShoppingList completed = ShoppingList.reconstitute(
                UUID.randomUUID(), "Fechada", null, ShoppingListStatus.COMPLETED, T0, T0, T0);

        when(repo.findById(missingId)).thenReturn(Optional.empty());
        when(repo.findById(completed.getId())).thenReturn(Optional.of(completed));

        UpdateShoppingListUseCase useCase = new UpdateShoppingListUseCase(repo, readModel, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(missingId, "Novo", null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(completed.getId(), "Novo", null))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void shouldDeleteActiveAndCompletedListsAndThrow404WhenMissing() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        ShoppingList active = ShoppingList.reconstitute(
                UUID.randomUUID(), "Ativa", null, ShoppingListStatus.ACTIVE, null, T0, T0);
        ShoppingList completed = ShoppingList.reconstitute(
                UUID.randomUUID(), "Concluída", null, ShoppingListStatus.COMPLETED, T0, T0, T0);
        UUID missingId = UUID.randomUUID();

        when(repo.findById(active.getId())).thenReturn(Optional.of(active));
        when(repo.findById(completed.getId())).thenReturn(Optional.of(completed));
        when(repo.findById(missingId)).thenReturn(Optional.empty());

        DeleteShoppingListUseCase useCase = new DeleteShoppingListUseCase(repo);

        useCase.execute(active.getId());
        useCase.execute(completed.getId());
        verify(repo).deleteById(active.getId());
        verify(repo).deleteById(completed.getId());

        assertThatThrownBy(() -> useCase.execute(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(repo, never()).deleteById(missingId);
    }

    @Test
    void shouldCompleteActiveListAndSetCompletedAt() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        ShoppingList active = ShoppingList.reconstitute(
                UUID.randomUUID(), "Mercado", null, ShoppingListStatus.ACTIVE, null, T0, T0);
        ShoppingListSummaryOutput completedSummary =
                summary(active.getId(), "Mercado", ShoppingListStatus.COMPLETED, T1);

        when(repo.findById(active.getId())).thenReturn(Optional.of(active));
        when(repo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(readModel.findSummaryById(active.getId())).thenReturn(Optional.of(completedSummary));

        CompleteShoppingListUseCase useCase = new CompleteShoppingListUseCase(repo, readModel, FIXED_CLOCK);
        ShoppingListSummaryOutput result = useCase.execute(active.getId());

        assertThat(result).isEqualTo(completedSummary);
        assertThat(active.getStatus()).isEqualTo(ShoppingListStatus.COMPLETED);
        assertThat(active.getCompletedAt()).isEqualTo(T1);
        assertThat(active.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectCompleteWhenMissingOrAlreadyCompleted() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        UUID missingId = UUID.randomUUID();
        ShoppingList completed = ShoppingList.reconstitute(
                UUID.randomUUID(), "Mercado", null, ShoppingListStatus.COMPLETED, T0, T0, T0);

        when(repo.findById(missingId)).thenReturn(Optional.empty());
        when(repo.findById(completed.getId())).thenReturn(Optional.of(completed));

        CompleteShoppingListUseCase useCase = new CompleteShoppingListUseCase(repo, readModel, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(completed.getId()))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void shouldReopenCompletedListAndClearCompletedAt() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        ShoppingList completed = ShoppingList.reconstitute(
                UUID.randomUUID(), "Mercado", null, ShoppingListStatus.COMPLETED, T0, T0, T0);
        ShoppingListSummaryOutput reopenedSummary =
                summary(completed.getId(), "Mercado", ShoppingListStatus.ACTIVE, null);

        when(repo.findById(completed.getId())).thenReturn(Optional.of(completed));
        when(repo.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(readModel.findSummaryById(completed.getId())).thenReturn(Optional.of(reopenedSummary));

        ReopenShoppingListUseCase useCase = new ReopenShoppingListUseCase(repo, readModel, FIXED_CLOCK);
        ShoppingListSummaryOutput result = useCase.execute(completed.getId());

        assertThat(result).isEqualTo(reopenedSummary);
        assertThat(completed.getStatus()).isEqualTo(ShoppingListStatus.ACTIVE);
        assertThat(completed.getCompletedAt()).isNull();
        assertThat(completed.getUpdatedAt()).isEqualTo(T1);
    }

    @Test
    void shouldRejectReopenWhenMissingOrAlreadyActive() {
        ShoppingListRepository repo = mock(ShoppingListRepository.class);
        ShoppingListReadModelPort readModel = mock(ShoppingListReadModelPort.class);
        UUID missingId = UUID.randomUUID();
        ShoppingList active = ShoppingList.reconstitute(
                UUID.randomUUID(), "Mercado", null, ShoppingListStatus.ACTIVE, null, T0, T0);

        when(repo.findById(missingId)).thenReturn(Optional.empty());
        when(repo.findById(active.getId())).thenReturn(Optional.of(active));

        ReopenShoppingListUseCase useCase = new ReopenShoppingListUseCase(repo, readModel, FIXED_CLOCK);

        assertThatThrownBy(() -> useCase.execute(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.execute(active.getId()))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(repo, never()).save(any());
    }

    private static ShoppingListSummaryOutput summary(
            UUID id, String title, ShoppingListStatus status, Instant completedAt) {
        return new ShoppingListSummaryOutput(
                id, title, null, status,
                0L, 0L, 0L, new BigDecimal("0.00"), new BigDecimal("0.00"),
                completedAt, T0, T1
        );
    }
}
