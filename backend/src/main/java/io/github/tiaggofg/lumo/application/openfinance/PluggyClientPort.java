package io.github.tiaggofg.lumo.application.openfinance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PluggyClientPort {

    String authenticate(UUID clientId, String clientSecret);

    String createConnectToken(String apiKey, String externalItemIdOrNull);

    PluggyItemPayload getItem(String apiKey, String externalItemId);

    PluggyItemPayload triggerItemRefresh(String apiKey, String externalItemId);

    List<PluggyAccountPayload> listAccounts(String apiKey, String externalItemId);

    PluggyTransactionsPage listTransactionsV2(String apiKey, String externalAccountId, LocalDate dateFrom, String afterCursor);

    List<PluggyBillPayload> listBills(String apiKey, String externalAccountId);

    List<PluggyTransactionPayload> listBillTransactions(String apiKey, String externalBillId);

    List<PluggyCategoryPayload> listCategories(String apiKey);

    record PluggyItemPayload(
            String id,
            Integer connectorId,
            String connectorName,
            String status,
            String executionStatus,
            String errorMessage
    ) {
    }

    record PluggyAccountPayload(
            String id,
            String type,
            String subtype,
            String name,
            String number,
            String currencyCode,
            BigDecimal balance,
            BigDecimal creditLimit,
            BigDecimal availableCreditLimit,
            LocalDate balanceCloseDate,
            LocalDate balanceDueDate
    ) {
    }

    record PluggyTransactionsPage(
            List<PluggyTransactionPayload> results,
            String nextAfterCursor
    ) {
    }

    record PluggyTransactionPayload(
            String id,
            String description,
            String merchantName,
            BigDecimal amount,
            String type,
            String status,
            LocalDate date,
            String categoryId,
            String categoryName,
            String billId,
            Integer installmentNumber,
            Integer totalInstallments
    ) {
    }

    record PluggyBillPayload(
            String id,
            LocalDate dueDate,
            LocalDate closeDate,
            BigDecimal totalAmount,
            String status
    ) {
    }

    record PluggyCategoryPayload(
            String id,
            String description,
            String descriptionTranslated,
            String parentId
    ) {
    }
}
