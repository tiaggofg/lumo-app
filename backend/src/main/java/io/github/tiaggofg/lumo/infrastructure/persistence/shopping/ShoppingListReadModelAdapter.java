package io.github.tiaggofg.lumo.infrastructure.persistence.shopping;

import io.github.tiaggofg.lumo.application.shopping.ShoppingListReadModelPort;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingItemUnit;
import io.github.tiaggofg.lumo.domain.shopping.ShoppingListStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class ShoppingListReadModelAdapter implements ShoppingListReadModelPort {

    private static final String SUMMARY_SELECT = """
            SELECT l.id,
                   l.title,
                   l.notes,
                   l.status,
                   l.completed_at,
                   l.created_at,
                   l.updated_at,
                   COUNT(i.id) AS total_items_count,
                   COUNT(CASE WHEN i.purchased THEN 1 END) AS purchased_items_count,
                   COUNT(CASE WHEN i.unit_price IS NOT NULL THEN 1 END) AS priced_items_count,
                   COALESCE(SUM(CASE WHEN i.purchased AND i.unit_price IS NOT NULL THEN ROUND(i.quantity * i.unit_price, 2) ELSE 0 END), 0) AS cart_total,
                   COALESCE(SUM(CASE WHEN i.unit_price IS NOT NULL THEN ROUND(i.quantity * i.unit_price, 2) ELSE 0 END), 0) AS estimated_total
            FROM shopping_lists l
            LEFT JOIN shopping_list_items i ON i.shopping_list_id = l.id
            """;

    private static final String SUMMARY_GROUP_BY = """
            GROUP BY l.id, l.title, l.notes, l.status, l.completed_at, l.created_at, l.updated_at
            """;

    private final EntityManager entityManager;

    @Inject
    public ShoppingListReadModelAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ShoppingListSummaryOutput> findAllByStatus(ShoppingListStatus status) {
        String sql;
        jakarta.persistence.Query query;
        if (status == null) {
            sql = SUMMARY_SELECT + SUMMARY_GROUP_BY
                    + " ORDER BY CASE WHEN l.status = 'ACTIVE' THEN 0 ELSE 1 END, l.updated_at DESC, l.created_at DESC";
            query = entityManager.createNativeQuery(sql);
        } else {
            String orderBy = status == ShoppingListStatus.ACTIVE
                    ? " ORDER BY l.updated_at DESC, l.created_at DESC"
                    : " ORDER BY l.completed_at DESC, l.updated_at DESC";
            sql = SUMMARY_SELECT + " WHERE l.status = :status " + SUMMARY_GROUP_BY + orderBy;
            query = entityManager.createNativeQuery(sql).setParameter("status", status.name());
        }

        List<Object[]> rows = query.getResultList();
        return rows.stream().map(ShoppingListReadModelAdapter::mapSummary).toList();
    }

    @Override
    public Optional<ShoppingListSummaryOutput> findSummaryById(UUID id) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(
                        SUMMARY_SELECT + " WHERE l.id = :id " + SUMMARY_GROUP_BY)
                .setParameter("id", id)
                .getResultList();
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(mapSummary(rows.getFirst()));
    }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<ShoppingListDetailOutput> findDetailById(UUID id) {
        Optional<ShoppingListSummaryOutput> summaryOpt = findSummaryById(id);
        if (summaryOpt.isEmpty()) {
            return Optional.empty();
        }

        List<Object[]> itemRows = entityManager.createNativeQuery("""
                SELECT i.id,
                       i.shopping_list_id,
                       i.name,
                       i.quantity,
                       i.unit,
                       i.section,
                       i.unit_price,
                       CASE WHEN i.unit_price IS NOT NULL THEN ROUND(i.quantity * i.unit_price, 2) ELSE NULL END AS subtotal,
                       i.purchased,
                       i.notes,
                       i.created_at,
                       i.updated_at
                FROM shopping_list_items i
                WHERE i.shopping_list_id = :id
                ORDER BY i.created_at ASC, i.id ASC
                """)
                .setParameter("id", id)
                .getResultList();

        List<ShoppingListItemOutput> items = itemRows.stream().map(ShoppingListReadModelAdapter::mapItem).toList();
        ShoppingListSummaryOutput s = summaryOpt.get();
        return Optional.of(new ShoppingListDetailOutput(
                s.id(),
                s.title(),
                s.notes(),
                s.status(),
                s.totalItemsCount(),
                s.purchasedItemsCount(),
                s.pricedItemsCount(),
                s.cartTotal(),
                s.estimatedTotal(),
                s.completedAt(),
                s.createdAt(),
                s.updatedAt(),
                items
        ));
    }

    private static ShoppingListSummaryOutput mapSummary(Object[] row) {
        return new ShoppingListSummaryOutput(
                toUuid(row[0]),
                (String) row[1],
                (String) row[2],
                ShoppingListStatus.valueOf((String) row[3]),
                ((Number) row[7]).longValue(),
                ((Number) row[8]).longValue(),
                ((Number) row[9]).longValue(),
                toBigDecimal(row[10]),
                toBigDecimal(row[11]),
                toInstant(row[4]),
                toInstant(row[5]),
                toInstant(row[6])
        );
    }

    private static ShoppingListItemOutput mapItem(Object[] row) {
        return new ShoppingListItemOutput(
                toUuid(row[0]),
                toUuid(row[1]),
                (String) row[2],
                toQuantity(row[3]),
                ShoppingItemUnit.valueOf((String) row[4]),
                (String) row[5],
                toNullableMoney(row[6]),
                toNullableMoney(row[7]),
                Boolean.TRUE.equals(row[8]),
                (String) row[9],
                toInstant(row[10]),
                toInstant(row[11])
        );
    }

    private static UUID toUuid(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof UUID uuid ? uuid : UUID.fromString(value.toString());
    }

    private static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal bd = value instanceof BigDecimal b ? b : new BigDecimal(value.toString());
        return bd.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal toNullableMoney(Object value) {
        return value == null ? null : toBigDecimal(value);
    }

    private static BigDecimal toQuantity(Object value) {
        BigDecimal bd = value instanceof BigDecimal b ? b : new BigDecimal(value.toString());
        BigDecimal stripped = bd.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0, RoundingMode.UNNECESSARY) : stripped;
    }

    private static Instant toInstant(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof OffsetDateTime odt) {
            return odt.toInstant();
        }
        if (value instanceof Timestamp ts) {
            return ts.toInstant();
        }
        return Instant.parse(value.toString());
    }
}
