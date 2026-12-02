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
    void shouldCreateOpenFinanceTablesConstraintsAndIndexes() {
        @SuppressWarnings("unchecked")
        List<String> tables = entityManager.createNativeQuery("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                """).getResultList();

        assertThat(tables).contains(
                "pluggy_connections",
                "bank_items",
                "bank_accounts",
                "credit_card_bills",
                "bank_transactions",
                "pluggy_categories",
                "pluggy_category_mappings",
                "pluggy_webhook_events"
        );

        @SuppressWarnings("unchecked")
        List<String> constraints = entityManager.createNativeQuery("""
                SELECT constraint_name
                FROM information_schema.table_constraints
                WHERE table_schema = 'public'
                  AND constraint_type = 'UNIQUE'
                """).getResultList();

        assertThat(constraints).contains(
                "uq_pluggy_connections_client_id",
                "uq_bank_items_conn_ext",
                "uq_bank_accounts_item_ext",
                "uq_cc_bills_account_ext",
                "uq_bank_tx_account_ext",
                "uq_webhook_events_conn_event"
        );

        @SuppressWarnings("unchecked")
        List<String> indexes = entityManager.createNativeQuery("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = 'public'
                  AND tablename IN ('credit_card_bills', 'bank_transactions')
                """).getResultList();

        assertThat(indexes).contains(
                "idx_cc_bills_inbox_due",
                "idx_cc_bills_linked_tx",
                "idx_bank_tx_inbox_date",
                "idx_bank_tx_bill_date",
                "idx_bank_tx_linked_tx"
        );
    }

    @Test
    void shouldSeedPluggyCategoriesAndDefaultMappings() {
        long categoriesCount = ((Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM pluggy_categories").getSingleResult()).longValue();
        long mappingsCount = ((Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM pluggy_category_mappings").getSingleResult()).longValue();

        assertThat(categoriesCount).isGreaterThanOrEqualTo(15L);
        assertThat(mappingsCount).isGreaterThanOrEqualTo(10L);
    }
}
