package io.github.tiaggofg.lumo.infrastructure.persistence.shopping;

import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort;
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
class ShoppingListReadModelIT {

    private static final Instant T1 = Instant.parse("2026-12-30T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-30T10:10:00Z");
    private static final Instant T3 = Instant.parse("2026-12-30T10:20:00Z");
    private static final Instant T4 = Instant.parse("2026-12-30T10:30:00Z");

    @Inject
    EntityManager entityManager;

    @Inject
    ShoppingListRepository listRepository;

    @Inject
    ShoppingListItemRepository itemRepository;

    @Inject
    ShoppingListReadModelPort readModelPort;

    @BeforeEach
    @Transactional
    void cleanDb() {
        entityManager.createNativeQuery("DELETE FROM shopping_list_items").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM shopping_lists").executeUpdate();
    }

    @Test
    @Transactional
    void shouldReturnZeroedCountsAndTotalsForEmptyList() {
        ShoppingList list = listRepository.save(ShoppingList.create("Lista vazia", null, T1));

        var summary = readModelPort.findSummaryById(list.getId()).orElseThrow();
        assertThat(summary.totalItemsCount()).isZero();
        assertThat(summary.purchasedItemsCount()).isZero();
        assertThat(summary.pricedItemsCount()).isZero();
        assertThat(summary.cartTotal()).isEqualTo(new BigDecimal("0.00"));
        assertThat(summary.estimatedTotal()).isEqualTo(new BigDecimal("0.00"));

        var detail = readModelPort.findDetailById(list.getId()).orElseThrow();
        assertThat(detail.items()).isEmpty();
    }

    @Test
    @Transactional
    void shouldAgreeWithDomainHalfUpMathAndAggregateMixedItemsCorrectly() {
        ShoppingList list = listRepository.save(ShoppingList.create("Supermercado", "Fim de ano", T1));

        // 0.333 * 29.90 = 9.9567 -> HALF_UP = 9.96 (purchased + priced)
        ShoppingListItem cheese = ShoppingListItem.create(
                list.getId(), "Queijo", new BigDecimal("0.333"), ShoppingItemUnit.KG,
                "Laticínios e Frios", new BigDecimal("29.90"), null, T1
        );
        cheese.markPurchased(true, T1);

        // 0.5 * 39.90 = 19.95 (pending + priced)
        ShoppingListItem meat = ShoppingListItem.create(
                list.getId(), "Picanha", new BigDecimal("0.5"), ShoppingItemUnit.KG,
                "Açougue", new BigDecimal("39.90"), null, T2
        );

        // purchased + unpriced
        ShoppingListItem bread = ShoppingListItem.create(
                list.getId(), "Pão francês", new BigDecimal("6"), ShoppingItemUnit.UN,
                "Padaria", null, null, T3
        );
        bread.markPurchased(true, T3);

        // pending + unpriced
        ShoppingListItem salt = ShoppingListItem.create(
                list.getId(), "Sal", BigDecimal.ONE, ShoppingItemUnit.PCT,
                null, null, null, T4
        );

        // Exact .xx5 tie (2.500 * 0.01 = 0.025 -> HALF_UP = 0.03, distinguishing from HALF_EVEN = 0.02)
        ShoppingListItem spice = ShoppingListItem.create(
                list.getId(), "Tempero", new BigDecimal("2.500"), ShoppingItemUnit.KG,
                null, new BigDecimal("0.01"), null, T4.plusSeconds(10)
        );
        spice.markPurchased(true, T4.plusSeconds(10));

        itemRepository.saveAll(List.of(cheese, meat, bread, salt, spice));

        var detail = readModelPort.findDetailById(list.getId()).orElseThrow();
        assertThat(detail.totalItemsCount()).isEqualTo(5L);
        assertThat(detail.purchasedItemsCount()).isEqualTo(3L);
        assertThat(detail.pricedItemsCount()).isEqualTo(3L);
        assertThat(detail.cartTotal()).isEqualTo(cheese.subtotal().add(spice.subtotal()).amount());
        assertThat(detail.cartTotal()).isEqualTo(new BigDecimal("9.99"));
        assertThat(detail.estimatedTotal()).isEqualTo(new BigDecimal("29.94"));

        var cheeseOutput = detail.items().getFirst();
        assertThat(cheeseOutput.quantity()).isEqualTo(new BigDecimal("0.333"));
        assertThat(cheeseOutput.unitPrice()).isEqualTo(new BigDecimal("29.90"));
        assertThat(cheeseOutput.subtotal()).isEqualTo(new BigDecimal("9.96"));
        assertThat(detail.items().get(1).quantity()).isEqualTo(new BigDecimal("0.5"));
        assertThat(detail.items().get(2).subtotal()).isNull();
        assertThat(detail.items().get(4).subtotal()).isEqualTo(new BigDecimal("0.03"));
    }

    @Test
    @Transactional
    void shouldOrderActiveCompletedAndUnfilteredListsDeterministically() {
        ShoppingList activeOlder = ShoppingList.reconstitute(
                UUID.randomUUID(), "Active Older", null, ShoppingListStatus.ACTIVE, null, T1, T2
        );
        ShoppingList activeNewerCreatedSameUpdated = ShoppingList.reconstitute(
                UUID.randomUUID(), "Active Newer Created", null, ShoppingListStatus.ACTIVE, null, T2, T2
        );
        ShoppingList activeLatest = ShoppingList.reconstitute(
                UUID.randomUUID(), "Active Latest", null, ShoppingListStatus.ACTIVE, null, T1, T4
        );
        ShoppingList completedEarlier = ShoppingList.reconstitute(
                UUID.randomUUID(), "Completed Earlier", null, ShoppingListStatus.COMPLETED, T2, T1, T4
        );
        ShoppingList completedLater = ShoppingList.reconstitute(
                UUID.randomUUID(), "Completed Later", null, ShoppingListStatus.COMPLETED, T3, T1, T3
        );
        listRepository.save(activeOlder);
        listRepository.save(activeNewerCreatedSameUpdated);
        listRepository.save(activeLatest);
        listRepository.save(completedEarlier);
        listRepository.save(completedLater);

        assertThat(readModelPort.findAllByStatus(ShoppingListStatus.ACTIVE))
                .extracting(ShoppingListReadModelPort.ShoppingListSummaryOutput::title)
                .containsExactly("Active Latest", "Active Newer Created", "Active Older");

        assertThat(readModelPort.findAllByStatus(ShoppingListStatus.COMPLETED))
                .extracting(ShoppingListReadModelPort.ShoppingListSummaryOutput::title)
                .containsExactly("Completed Later", "Completed Earlier");

        assertThat(readModelPort.findAllByStatus(null))
                .extracting(ShoppingListReadModelPort.ShoppingListSummaryOutput::status)
                .containsExactly(
                        ShoppingListStatus.ACTIVE,
                        ShoppingListStatus.ACTIVE,
                        ShoppingListStatus.ACTIVE,
                        ShoppingListStatus.COMPLETED,
                        ShoppingListStatus.COMPLETED
                );
    }

    @Test
    @Transactional
    void shouldOrderDetailItemsByCreatedAtAscAndIdAscAndReturnEmptyForUnknownId() {
        assertThat(readModelPort.findDetailById(UUID.randomUUID())).isEmpty();
        assertThat(readModelPort.findSummaryById(UUID.randomUUID())).isEmpty();

        ShoppingList list = listRepository.save(ShoppingList.create("Itens ordenados", null, T1));
        UUID lowId = UUID.fromString("00000000-0000-0000-0000-000000000010");
        UUID highId = UUID.fromString("00000000-0000-0000-0000-000000000020");

        ShoppingListItem late = ShoppingListItem.create(list.getId(), "Terceiro", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, null, T3);
        ShoppingListItem tieHigh = ShoppingListItem.reconstitute(
                highId, list.getId(), "Segundo", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, false, null, T1, T1
        );
        ShoppingListItem tieLow = ShoppingListItem.reconstitute(
                lowId, list.getId(), "Primeiro", BigDecimal.ONE, ShoppingItemUnit.UN, null, null, false, null, T1, T1
        );
        itemRepository.saveAll(List.of(late, tieHigh, tieLow));

        var detail = readModelPort.findDetailById(list.getId()).orElseThrow();
        assertThat(detail.items())
                .extracting(ShoppingListReadModelPort.ShoppingListItemOutput::name)
                .containsExactly("Primeiro", "Segundo", "Terceiro");
    }
}
