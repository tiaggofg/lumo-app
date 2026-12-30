package io.github.tiaggofg.lumo.infrastructure.persistence.shopping;

import io.github.tiaggofg.lumo.domain.shopping.ShoppingItemUnit;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingList;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItem;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListItemRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListRepository;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListStatus;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class ShoppingListPersistenceIT {

    private static final Instant T1 = Instant.parse("2026-12-30T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-30T10:05:00Z");
    private static final Instant T3 = Instant.parse("2026-12-30T10:10:00Z");

    @Inject
    EntityManager entityManager;

    @Inject
    ShoppingListRepository listRepository;

    @Inject
    ShoppingListItemRepository itemRepository;

    @BeforeEach
    @Transactional
    void cleanDb() {
        entityManager.createNativeQuery("DELETE FROM shopping_list_items").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM shopping_lists").executeUpdate();
    }

    @Test
    @Transactional
    void shouldPersistUpdateCompleteAndReloadShoppingList() {
        ShoppingList list = listRepository.save(ShoppingList.create("Mercado", "Semana 1", T1));

        ShoppingList loaded = listRepository.findById(list.getId()).orElseThrow();
        assertThat(loaded.getTitle()).isEqualTo("Mercado");
        assertThat(loaded.getNotes()).isEqualTo("Semana 1");
        assertThat(loaded.getStatus()).isEqualTo(ShoppingListStatus.ACTIVE);
        assertThat(loaded.getCompletedAt()).isNull();

        loaded.update("Feira", null, T2);
        loaded.complete(T3);
        listRepository.save(loaded);

        ShoppingList completed = listRepository.findById(list.getId()).orElseThrow();
        assertThat(completed.getTitle()).isEqualTo("Feira");
        assertThat(completed.getNotes()).isNull();
        assertThat(completed.getStatus()).isEqualTo(ShoppingListStatus.COMPLETED);
        assertThat(completed.getCompletedAt()).isEqualTo(T3);
        assertThat(completed.getUpdatedAt()).isEqualTo(T3);
    }

    @Test
    @Transactional
    void shouldOrderItemsByCreatedAtAscAndTieBreakByIdAsc() {
        ShoppingList list = listRepository.save(ShoppingList.create("Compras", null, T1));
        UUID lowId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID highId = UUID.fromString("00000000-0000-0000-0000-000000000099");

        ShoppingListItem late = ShoppingListItem.create(list.getId(), "Late", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, null, T2);
        ShoppingListItem tieHigh = ShoppingListItem.reconstitute(
                highId, list.getId(), "Tie High", new BigDecimal("0.333"), ShoppingItemUnit.KG,
                "Hortifruti", new BigDecimal("29.90"), false, null, T1, T1
        );
        ShoppingListItem tieLow = ShoppingListItem.reconstitute(
                lowId, list.getId(), "Tie Low", BigDecimal.ONE, ShoppingItemUnit.UN,
                null, null, false, null, T1, T1
        );
        itemRepository.saveAll(List.of(late, tieHigh, tieLow));

        List<ShoppingListItem> ordered = itemRepository.findAllByListIdOrdered(list.getId());
        assertThat(ordered).extracting(ShoppingListItem::getId)
                .containsExactly(lowId, highId, late.getId());
        assertThat(ordered.get(1).getQuantity()).isEqualTo(new BigDecimal("0.333"));
        assertThat(ordered.get(1).getUnitPrice()).isEqualTo(new BigDecimal("29.90"));
    }

    @Test
    @Transactional
    void shouldReturnEmptyWhenItemBelongsToAnotherList() {
        ShoppingList first = listRepository.save(ShoppingList.create("Lista 1", null, T1));
        ShoppingList second = listRepository.save(ShoppingList.create("Lista 2", null, T1));
        ShoppingListItem item = itemRepository.save(
                ShoppingListItem.create(first.getId(), "Arroz", BigDecimal.ONE, ShoppingItemUnit.KG, null, null, null, T1)
        );

        assertThat(itemRepository.findByIdAndListId(item.getId(), first.getId())).isPresent();
        assertThat(itemRepository.findByIdAndListId(item.getId(), second.getId())).isEmpty();
    }

    @Test
    @Transactional
    void shouldUncheckAllAndDeletePurchasedReturningExactCountsIncludingZero() {
        ShoppingList list = listRepository.save(ShoppingList.create("Churrasco", null, T1));
        ShoppingListItem a = ShoppingListItem.create(list.getId(), "Carvão", BigDecimal.ONE, ShoppingItemUnit.PCT, null, null, null, T1);
        ShoppingListItem b = ShoppingListItem.create(list.getId(), "Gelo", BigDecimal.ONE, ShoppingItemUnit.PCT, null, null, null, T1);
        ShoppingListItem c = ShoppingListItem.create(list.getId(), "Sal", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, null, T1);
        a.markPurchased(true, T1);
        b.markPurchased(true, T1);
        itemRepository.saveAll(List.of(a, b, c));

        assertThat(itemRepository.uncheckAllByListId(list.getId(), T2)).isEqualTo(2);
        assertThat(itemRepository.uncheckAllByListId(list.getId(), T3)).isZero();

        List<ShoppingListItem> afterUncheck = itemRepository.findAllByListIdOrdered(list.getId());
        assertThat(afterUncheck).allMatch(item -> !item.isPurchased());
        assertThat(afterUncheck).filteredOn(item -> item.getId().equals(a.getId()) || item.getId().equals(b.getId()))
                .allMatch(item -> item.getUpdatedAt().equals(T2));

        assertThat(itemRepository.deletePurchasedByListId(list.getId())).isZero();

        ShoppingListItem reloadA = itemRepository.findByIdAndListId(a.getId(), list.getId()).orElseThrow();
        reloadA.markPurchased(true, T3);
        itemRepository.save(reloadA);

        assertThat(itemRepository.deletePurchasedByListId(list.getId())).isEqualTo(1);
        assertThat(itemRepository.findAllByListIdOrdered(list.getId()))
                .extracting(ShoppingListItem::getName)
                .containsExactlyInAnyOrder("Gelo", "Sal");
    }

    @Test
    @Transactional
    void shouldCascadeDeleteItemsWhenParentListIsDeleted() {
        ShoppingList list = listRepository.save(ShoppingList.create("Viagem", null, T1));
        itemRepository.saveAll(List.of(
                ShoppingListItem.create(list.getId(), "Protetor solar", BigDecimal.ONE, ShoppingItemUnit.UN, "Farmácia", null, null, T1),
                ShoppingListItem.create(list.getId(), "Adaptador", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, null, T1)
        ));

        listRepository.deleteById(list.getId());

        assertThat(listRepository.findById(list.getId())).isEmpty();
        long remainingItems = ((Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM shopping_list_items WHERE shopping_list_id = :id")
                .setParameter("id", list.getId())
                .getSingleResult()).longValue();
        assertThat(remainingItems).isZero();
    }
}
