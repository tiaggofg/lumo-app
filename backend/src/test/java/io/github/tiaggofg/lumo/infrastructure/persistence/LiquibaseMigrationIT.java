package io.github.tiaggofg.lumo.infrastructure.persistence;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class LiquibaseMigrationIT {

    @Inject
    EntityManager entityManager;

    @Test
    void shouldCreateAllSixCoreTables() {
        @SuppressWarnings("unchecked")
        List<String> tables = entityManager.createNativeQuery("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                """).getResultList();

        assertThat(tables).contains(
                "categories",
                "beneficiaries",
                "monthly_budgets",
                "recurring_transactions",
                "transactions",
                "recurring_occurrence_exclusions",
                "users",
                "refresh_sessions"
        );
    }

    @Test
    void shouldCreateAuthUniqueConstraintsAndIndexes() {
        @SuppressWarnings("unchecked")
        List<String> constraints = entityManager.createNativeQuery("""
                SELECT constraint_name
                FROM information_schema.table_constraints
                WHERE table_schema = 'public'
                  AND table_name IN ('users', 'refresh_sessions')
                  AND constraint_type = 'UNIQUE'
                """).getResultList();

        assertThat(constraints).contains(
                "uq_users_google_sub",
                "uq_users_email",
                "uq_refresh_sessions_token_hash"
        );

        @SuppressWarnings("unchecked")
        List<String> indexes = entityManager.createNativeQuery("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = 'public'
                  AND tablename = 'refresh_sessions'
                """).getResultList();

        assertThat(indexes).contains(
                "idx_refresh_sessions_user_id",
                "idx_refresh_sessions_expires_at"
        );
    }

    @Test
    void shouldCreatePartialUniqueIndexOnTransactionsForRecurrenceMaterialization() {
        @SuppressWarnings("unchecked")
        List<String> indexDefs = entityManager.createNativeQuery("""
                SELECT indexdef
                FROM pg_indexes
                WHERE schemaname = 'public'
                  AND indexname = 'uq_transactions_budget_recurring'
                """).getResultList();

        assertThat(indexDefs).hasSize(1);
        assertThat(indexDefs.getFirst())
                .containsIgnoringCase("UNIQUE INDEX")
                .containsIgnoringCase("monthly_budget_id")
                .containsIgnoringCase("source_recurring_transaction_id")
                .containsIgnoringCase("WHERE (source_recurring_transaction_id IS NOT NULL)");
    }

    @Test
    void shouldSeedDefaultCategoriesIncludingReimbursementAndDefaultFamiliaBeneficiary() {
        long expenseCount = ((Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM categories WHERE type = 'EXPENSE'").getSingleResult()).longValue();
        long incomeCount = ((Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM categories WHERE type = 'INCOME'").getSingleResult()).longValue();
        @SuppressWarnings("unchecked")
        List<String> beneficiaryNames = entityManager.createNativeQuery(
                "SELECT name FROM beneficiaries").getResultList();

        assertThat(expenseCount).isEqualTo(9L);
        assertThat(incomeCount).isEqualTo(4L);
        assertThat(beneficiaryNames).contains("Família");
    }

    @Test
    void shouldSeedReimbursementIncomeCategoryActive() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT name, type, color, icon, active
                FROM categories
                WHERE LOWER(name) = LOWER('Reembolso / Rateio')
                  AND type = 'INCOME'
                """).getResultList();

        assertThat(rows).hasSize(1);
        Object[] row = rows.getFirst();
        assertThat(row[0]).isEqualTo("Reembolso / Rateio");
        assertThat(row[1]).isEqualTo("INCOME");
        assertThat(row[2]).isEqualTo("#0EA5E9");
        assertThat(row[3]).isEqualTo("pi pi-users");
        assertThat(row[4]).isEqualTo(Boolean.TRUE);
    }

    @Test
    void shouldAddOriginIdColumnsAndPartialIndex() {
        @SuppressWarnings("unchecked")
        List<String> tablesWithOrigin = entityManager.createNativeQuery("""
                SELECT table_name
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND column_name = 'origin_id'
                """).getResultList();

        assertThat(tablesWithOrigin).contains("transactions", "recurring_transactions");

        @SuppressWarnings("unchecked")
        List<String> indexDefs = entityManager.createNativeQuery("""
                SELECT indexdef
                FROM pg_indexes
                WHERE schemaname = 'public'
                  AND indexname = 'idx_transactions_origin_id'
                """).getResultList();

        assertThat(indexDefs).hasSize(1);
    }

    @Test
    void shouldCreateShoppingTablesConstraintsIndexesCascadeAndZeroFinancialFks() {
        @SuppressWarnings("unchecked")
        List<String> tables = entityManager.createNativeQuery("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN ('shopping_lists', 'shopping_list_items')
                """).getResultList();
        assertThat(tables).containsExactlyInAnyOrder("shopping_lists", "shopping_list_items");

        @SuppressWarnings("unchecked")
        List<String> listColumns = entityManager.createNativeQuery("""
                SELECT column_name
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'shopping_lists'
                """).getResultList();
        assertThat(listColumns).doesNotContain(
                "cart_total",
                "estimated_total",
                "total_items_count",
                "purchased_items_count",
                "priced_items_count"
        );

        @SuppressWarnings("unchecked")
        List<String> checkDefs = entityManager.createNativeQuery("""
                SELECT pg_get_constraintdef(c.oid)
                FROM pg_constraint c
                JOIN pg_class t ON t.oid = c.conrelid
                JOIN pg_namespace n ON n.oid = t.relnamespace
                WHERE n.nspname = 'public'
                  AND t.relname IN ('shopping_lists', 'shopping_list_items')
                  AND c.contype = 'c'
                """).getResultList();
        assertThat(checkDefs)
                .anyMatch(d -> d.contains("status") && d.contains("completed_at") && d.contains("ACTIVE") && d.contains("COMPLETED"))
                .anyMatch(d -> d.contains("quantity") && d.contains("99999.999"))
                .anyMatch(d -> d.contains("unit") && d.contains("PAR") && d.contains("KG"))
                .anyMatch(d -> d.contains("unit_price") && d.contains("99999999.99"));

        @SuppressWarnings("unchecked")
        List<String> indexes = entityManager.createNativeQuery("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = 'public'
                  AND tablename IN ('shopping_lists', 'shopping_list_items')
                """).getResultList();
        assertThat(indexes).contains(
                "idx_shopping_lists_active_order",
                "idx_shopping_lists_completed_order",
                "idx_shopping_list_items_list_order",
                "idx_shopping_list_items_list_purchased"
        );

        @SuppressWarnings("unchecked")
        List<Object[]> foreignKeys = entityManager.createNativeQuery("""
                SELECT tc.table_name,
                       ccu.table_name AS referenced_table,
                       rc.delete_rule
                FROM information_schema.table_constraints tc
                JOIN information_schema.referential_constraints rc
                  ON rc.constraint_name = tc.constraint_name
                 AND rc.constraint_schema = tc.table_schema
                JOIN information_schema.constraint_column_usage ccu
                  ON ccu.constraint_name = tc.constraint_name
                 AND ccu.constraint_schema = tc.table_schema
                WHERE tc.table_schema = 'public'
                  AND tc.constraint_type = 'FOREIGN KEY'
                  AND tc.table_name IN ('shopping_lists', 'shopping_list_items')
                """).getResultList();
        assertThat(foreignKeys).hasSize(1);
        Object[] fk = foreignKeys.getFirst();
        assertThat(fk[0]).isEqualTo("shopping_list_items");
        assertThat(fk[1]).isEqualTo("shopping_lists");
        assertThat(fk[2]).isEqualTo("CASCADE");
    }
}
