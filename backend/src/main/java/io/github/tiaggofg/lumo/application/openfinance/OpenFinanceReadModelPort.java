package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankAccountSubtype;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxHeuristicHint;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.ReconciliationCandidateScorer;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface OpenFinanceReadModelPort {

    OpenFinanceOverviewView getOverview();

    CreditCardDetailView getCreditCardDetail(UUID accountId, UUID billIdOrNull, String searchOrNull);

    InboxPageView listInboxItems(InboxFilter filter);

    long countPendingInboxItems();

    List<CategoryMappingView> listCategoryMappings(String searchOrNull);

    List<ReconciliationCandidateScorer.BudgetTransactionCandidate> findBudgetTransactionCandidates(String competenceMonth);

    record OpenFinanceOverviewView(
            boolean hasConnections,
            BigDecimal totalBankBalance,
            long pendingInboxCount,
            List<AccountSummaryView> bankAccounts,
            List<CreditCardSummaryView> creditCards
    ) {
    }

    record AccountSummaryView(
            UUID id,
            UUID bankItemId,
            String institutionName,
            BankItemExecutionStatus itemStatus,
            String name,
            String customName,
            String displayName,
            BankAccountType accountType,
            BankAccountSubtype subtype,
            String numberMask,
            String currencyCode,
            BigDecimal balance,
            UUID defaultBeneficiaryId,
            String defaultBeneficiaryName,
            boolean syncToInbox,
            Instant lastSyncedAt
    ) {
    }

    record CreditCardSummaryView(
            UUID id,
            UUID bankItemId,
            String institutionName,
            BankItemExecutionStatus itemStatus,
            String name,
            String customName,
            String displayName,
            String numberMask,
            String currencyCode,
            BigDecimal currentBillAmount,
            BigDecimal creditLimit,
            BigDecimal availableCreditLimit,
            LocalDate balanceCloseDate,
            LocalDate balanceDueDate,
            UUID defaultBeneficiaryId,
            String defaultBeneficiaryName,
            boolean syncToInbox,
            Instant lastSyncedAt
    ) {
    }

    record CreditCardDetailView(
            CreditCardSummaryView card,
            List<CreditCardBillSummaryView> bills,
            CreditCardBillSummaryView selectedBill,
            BigDecimal filteredPurchasesTotal,
            List<CreditCardPurchaseView> purchases
    ) {
    }

    record CreditCardBillSummaryView(
            UUID id,
            String externalBillId,
            CreditCardBillStatus status,
            LocalDate dueDate,
            LocalDate closeDate,
            BigDecimal totalAmount,
            InboxStatus inboxStatus,
            UUID linkedTransactionId,
            UUID linkedBudgetId,
            String linkedCompetenceMonth
    ) {
    }

    record CreditCardPurchaseView(
            UUID id,
            LocalDate transactionDate,
            String description,
            String merchantName,
            BigDecimal amount,
            String pluggyCategoryId,
            String pluggyCategoryName,
            Integer installmentNumber,
            Integer totalInstallments,
            BankTransactionStatus bankStatus
    ) {
    }

    record InboxFilter(
            InboxStatus status,
            UUID accountId,
            InboxSourceType sourceType,
            String competenceMonth,
            String search
    ) {
    }

    record InboxPageView(
            long pendingCount,
            List<InboxItemView> items
    ) {
    }

    record InboxItemView(
            InboxSourceType sourceType,
            UUID id,
            UUID bankAccountId,
            String accountDisplayName,
            String institutionName,
            TransactionType transactionType,
            String description,
            String suggestedDescription,
            BigDecimal amount,
            LocalDate referenceDate,
            String competenceMonth,
            InboxStatus inboxStatus,
            TransactionStatus suggestedStatus,
            BankTransactionStatus bankStatus,
            CreditCardBillStatus billStatus,
            InboxHeuristicHint heuristicHint,
            String pluggyCategoryId,
            String pluggyCategoryName,
            UUID suggestedCategoryId,
            String suggestedCategoryName,
            UUID suggestedBeneficiaryId,
            String suggestedBeneficiaryName,
            UUID linkedTransactionId,
            UUID linkedBudgetId,
            boolean targetBudgetExists,
            boolean deletedAtProvider
    ) {
    }

    record CategoryMappingView(
            String pluggyCategoryId,
            String description,
            String descriptionTranslated,
            String parentId,
            UUID lumoCategoryId,
            String lumoCategoryName,
            TransactionType lumoCategoryType
    ) {
    }
}
