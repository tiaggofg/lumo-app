package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.OpenFinanceReadModelPort;
import io.github.tiaggofg.lumo.domain.catalog.Beneficiary;
import io.github.tiaggofg.lumo.domain.catalog.Category;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxSourceType;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategory;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.ReconciliationCandidateScorer;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.CompetenceMonth;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import io.github.tiaggofg.lumo.infrastructure.persistence.budget.MonthlyBudgetJpaEntity;
import io.github.tiaggofg.lumo.infrastructure.persistence.catalog.BeneficiaryJpaEntity;
import io.github.tiaggofg.lumo.infrastructure.persistence.catalog.CategoryJpaEntity;
import io.github.tiaggofg.lumo.infrastructure.persistence.transaction.TransactionJpaEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
public class OpenFinanceReadModelAdapter implements OpenFinanceReadModelPort {

    private static final String PLUGGY_CREDIT_CARD_PAYMENT_CATEGORY = "05070000";

    private final EntityManager entityManager;

    @Inject
    public OpenFinanceReadModelAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public OpenFinanceOverviewView getOverview() {
        long connCount = entityManager.createQuery("SELECT COUNT(c) FROM PluggyConnectionJpaEntity c", Long.class)
                .getSingleResult();
        boolean hasConnections = connCount > 0;

        Map<UUID, BankItem> itemsById = loadItemsById();
        Map<UUID, Beneficiary> activeBeneficiaries = loadActiveBeneficiariesById();
        Map<UUID, CreditCardBill> openBillsByAccountId = loadOpenBillsByAccountId();
        List<BankAccount> accounts = loadAllAccounts();

        List<AccountSummaryView> bankAccounts = new ArrayList<>();
        List<CreditCardSummaryView> creditCards = new ArrayList<>();
        BigDecimal totalBankBalance = BigDecimal.ZERO;

        for (BankAccount account : accounts) {
            BankItem item = itemsById.get(account.getBankItemId());
            String institutionName = item != null ? item.getConnectorName() : "Instituição";
            var itemStatus = item != null ? item.getExecutionStatus() : io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus.UPDATED;
            var lastSyncedAt = item != null ? item.getLastSyncedAt() : null;
            Beneficiary ben = account.getDefaultBeneficiaryId() != null
                    ? activeBeneficiaries.get(account.getDefaultBeneficiaryId())
                    : null;
            UUID benId = ben != null ? ben.getId() : null;
            String benName = ben != null ? ben.getName() : null;

            if (account.isCreditCard()) {
                CreditCardBill openBill = openBillsByAccountId.get(account.getId());
                BigDecimal currentBillAmount = openBill != null ? openBill.getTotalAmount() : account.getBalance();
                LocalDate effectiveDueDate = openBill != null ? openBill.getDueDate() : account.getBalanceDueDate();
                creditCards.add(new CreditCardSummaryView(
                        account.getId(),
                        account.getBankItemId(),
                        institutionName,
                        itemStatus,
                        account.getName(),
                        account.getCustomName(),
                        account.displayName(),
                        account.getNumberMask(),
                        account.getCurrencyCode(),
                        currentBillAmount,
                        account.getCreditLimit(),
                        account.getAvailableCreditLimit(),
                        account.getBalanceCloseDate(),
                        effectiveDueDate,
                        benId,
                        benName,
                        account.isSyncToInbox(),
                        lastSyncedAt
                ));
            } else {
                totalBankBalance = totalBankBalance.add(account.getBalance());
                bankAccounts.add(new AccountSummaryView(
                        account.getId(),
                        account.getBankItemId(),
                        institutionName,
                        itemStatus,
                        account.getName(),
                        account.getCustomName(),
                        account.displayName(),
                        account.getAccountType(),
                        account.getSubtype(),
                        account.getNumberMask(),
                        account.getCurrencyCode(),
                        account.getBalance(),
                        benId,
                        benName,
                        account.isSyncToInbox(),
                        lastSyncedAt
                ));
            }
        }

        bankAccounts.sort(Comparator
                .comparing(AccountSummaryView::institutionName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AccountSummaryView::displayName, String.CASE_INSENSITIVE_ORDER));
        creditCards.sort(Comparator
                .comparing(CreditCardSummaryView::institutionName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(CreditCardSummaryView::displayName, String.CASE_INSENSITIVE_ORDER));

        return new OpenFinanceOverviewView(
                hasConnections,
                totalBankBalance,
                countPendingInboxItems(),
                bankAccounts,
                creditCards
        );
    }

    @Override
    public CreditCardDetailView getCreditCardDetail(UUID accountId, UUID billIdOrNull, String searchOrNull) {
        BankAccountJpaEntity accountEntity = entityManager.find(BankAccountJpaEntity.class, accountId);
        if (accountEntity == null) {
            throw new ResourceNotFoundException("Bank account not found: " + accountId);
        }
        BankAccount account = accountEntity.toDomain();
        if (!account.isCreditCard()) {
            throw new BusinessRuleViolationException("Account is not a credit card: " + accountId);
        }

        BankItemJpaEntity itemEntity = entityManager.find(BankItemJpaEntity.class, account.getBankItemId());
        BankItem item = itemEntity != null ? itemEntity.toDomain() : null;
        Map<UUID, Beneficiary> activeBeneficiaries = loadActiveBeneficiariesById();
        Beneficiary ben = account.getDefaultBeneficiaryId() != null
                ? activeBeneficiaries.get(account.getDefaultBeneficiaryId())
                : null;

        List<CreditCardBill> rawBills = entityManager.createQuery(
                        "SELECT b FROM CreditCardBillJpaEntity b WHERE b.bankAccountId = :accountId",
                        CreditCardBillJpaEntity.class
                )
                .setParameter("accountId", accountId)
                .getResultStream()
                .map(CreditCardBillJpaEntity::toDomain)
                .sorted(Comparator
                        .comparing((CreditCardBill b) -> b.getStatus() == CreditCardBillStatus.OPEN ? 0 : 1)
                        .thenComparing(CreditCardBill::getDueDate, Comparator.reverseOrder()))
                .toList();

        CreditCardBill openBill = rawBills.stream()
                .filter(b -> b.getStatus() == CreditCardBillStatus.OPEN)
                .findFirst()
                .orElse(null);

        CreditCardSummaryView cardSummary = new CreditCardSummaryView(
                account.getId(),
                account.getBankItemId(),
                item != null ? item.getConnectorName() : "Cartão",
                item != null ? item.getExecutionStatus() : io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus.UPDATED,
                account.getName(),
                account.getCustomName(),
                account.displayName(),
                account.getNumberMask(),
                account.getCurrencyCode(),
                openBill != null ? openBill.getTotalAmount() : account.getBalance(),
                account.getCreditLimit(),
                account.getAvailableCreditLimit(),
                account.getBalanceCloseDate(),
                openBill != null ? openBill.getDueDate() : account.getBalanceDueDate(),
                ben != null ? ben.getId() : null,
                ben != null ? ben.getName() : null,
                account.isSyncToInbox(),
                item != null ? item.getLastSyncedAt() : null
        );

        Map<UUID, LinkedBudgetInfo> linkedBudgetByTxId = loadLinkedBudgetInfo(
                rawBills.stream().map(CreditCardBill::getLinkedTransactionId).filter(java.util.Objects::nonNull).toList()
        );

        List<CreditCardBillSummaryView> billViews = rawBills.stream()
                .map(b -> {
                    LinkedBudgetInfo info = b.getLinkedTransactionId() != null
                            ? linkedBudgetByTxId.get(b.getLinkedTransactionId())
                            : null;
                    return new CreditCardBillSummaryView(
                            b.getId(),
                            b.getExternalBillId(),
                            b.getStatus(),
                            b.getDueDate(),
                            b.getCloseDate(),
                            b.getTotalAmount(),
                            b.getInboxStatus(),
                            b.getLinkedTransactionId(),
                            info != null ? info.budgetId() : null,
                            info != null ? info.competenceMonth() : null
                    );
                })
                .toList();

        CreditCardBillSummaryView selectedBill = null;
        if (billIdOrNull != null) {
            selectedBill = billViews.stream()
                    .filter(b -> b.id().equals(billIdOrNull))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Credit card bill not found: " + billIdOrNull));
        } else if (!billViews.isEmpty()) {
            selectedBill = billViews.getFirst();
        }

        List<CreditCardPurchaseView> purchases = new ArrayList<>();
        BigDecimal filteredTotal = BigDecimal.ZERO;
        if (selectedBill != null) {
            String normalizedSearch = normalizeSearch(searchOrNull);
            List<BankTransaction> billTxs = entityManager.createQuery(
                            "SELECT t FROM BankTransactionJpaEntity t WHERE t.creditCardBillId = :billId AND t.deletedAtProvider = false ORDER BY t.transactionDate DESC, t.createdAt DESC",
                            BankTransactionJpaEntity.class
                    )
                    .setParameter("billId", selectedBill.id())
                    .getResultStream()
                    .map(BankTransactionJpaEntity::toDomain)
                    .toList();

            for (BankTransaction tx : billTxs) {
                if (normalizedSearch != null && !matchesSearch(normalizedSearch, tx.getDescription(), tx.getMerchantName(), tx.getPluggyCategoryName())) {
                    continue;
                }
                filteredTotal = filteredTotal.add(tx.getAmount());
                purchases.add(new CreditCardPurchaseView(
                        tx.getId(),
                        tx.getTransactionDate(),
                        tx.getDescription(),
                        tx.getMerchantName(),
                        tx.getAmount(),
                        tx.getPluggyCategoryId(),
                        tx.getPluggyCategoryName(),
                        tx.getInstallmentNumber(),
                        tx.getTotalInstallments(),
                        tx.getBankStatus()
                ));
            }
        }

        return new CreditCardDetailView(cardSummary, billViews, selectedBill, filteredTotal, purchases);
    }

    @Override
    public InboxPageView listInboxItems(InboxFilter filter) {
        long pendingCount = countPendingInboxItems();
        InboxFilter safeFilter = filter != null ? filter : new InboxFilter(null, null, null, null, null);
        String normalizedSearch = normalizeSearch(safeFilter.search());

        Map<UUID, PluggyConnection> connectionsById = loadConnectionsById();
        Map<UUID, BankItem> itemsById = loadItemsById();
        Map<UUID, BankAccount> accountsById = loadAccountsById();
        Map<UUID, Category> activeCategories = loadActiveCategoriesById();
        Map<UUID, Beneficiary> activeBeneficiaries = loadActiveBeneficiariesById();
        Map<String, UUID> mappingsByPluggyCat = loadCategoryMappingsMap();
        Set<String> existingBudgetMonths = loadExistingBudgetMonths();

        UUID defaultCardCategoryId = resolveCreditCardCategoryId(mappingsByPluggyCat, activeCategories);

        List<BankTransaction> bankTxs = (safeFilter.sourceType() == null || safeFilter.sourceType() == InboxSourceType.BANK_TRANSACTION)
                ? loadEligibleBankTransactions(safeFilter.status(), safeFilter.accountId())
                : List.of();
        List<CreditCardBill> bills = (safeFilter.sourceType() == null || safeFilter.sourceType() == InboxSourceType.CREDIT_CARD_BILL)
                ? loadEligibleBills(safeFilter.status(), safeFilter.accountId())
                : List.of();

        List<UUID> linkedTxIds = new ArrayList<>();
        bankTxs.stream().map(BankTransaction::getLinkedTransactionId).filter(java.util.Objects::nonNull).forEach(linkedTxIds::add);
        bills.stream().map(CreditCardBill::getLinkedTransactionId).filter(java.util.Objects::nonNull).forEach(linkedTxIds::add);
        Map<UUID, LinkedBudgetInfo> linkedBudgetByTxId = loadLinkedBudgetInfo(linkedTxIds);

        List<InboxItemView> results = new ArrayList<>();

        for (BankTransaction tx : bankTxs) {
            BankAccount account = accountsById.get(tx.getBankAccountId());
            if (account == null) {
                continue;
            }
            BankItem item = itemsById.get(account.getBankItemId());
            PluggyConnection conn = item != null ? connectionsById.get(item.getPluggyConnectionId()) : null;
            String competenceMonth = toCompetenceMonth(tx.getTransactionDate());
            if (safeFilter.competenceMonth() != null && !safeFilter.competenceMonth().isBlank()
                    && !safeFilter.competenceMonth().trim().equals(competenceMonth)) {
                continue;
            }
            String institutionName = item != null ? item.getConnectorName() : "Banco";
            if (normalizedSearch != null && !matchesSearch(normalizedSearch,
                    tx.getDescription(), tx.getMerchantName(), account.displayName(), institutionName, tx.getPluggyCategoryName())) {
                continue;
            }

            UUID mappedCatId = tx.getPluggyCategoryId() != null ? mappingsByPluggyCat.get(tx.getPluggyCategoryId()) : null;
            Category suggestedCat = mappedCatId != null ? activeCategories.get(mappedCatId) : null;
            Beneficiary suggestedBen = resolveBeneficiary(account, conn, activeBeneficiaries);
            LinkedBudgetInfo linkedInfo = tx.getLinkedTransactionId() != null ? linkedBudgetByTxId.get(tx.getLinkedTransactionId()) : null;

            results.add(new InboxItemView(
                    InboxSourceType.BANK_TRANSACTION,
                    tx.getId(),
                    account.getId(),
                    account.displayName(),
                    institutionName,
                    tx.toTransactionType(),
                    tx.getDescription(),
                    tx.suggestedDescription(),
                    tx.getAmount(),
                    tx.getTransactionDate(),
                    competenceMonth,
                    tx.getInboxStatus(),
                    tx.targetTransactionStatus(),
                    tx.getBankStatus(),
                    null,
                    tx.getHeuristicHint(),
                    tx.getPluggyCategoryId(),
                    tx.getPluggyCategoryName(),
                    suggestedCat != null ? suggestedCat.getId() : null,
                    suggestedCat != null ? suggestedCat.getName() : null,
                    suggestedBen != null ? suggestedBen.getId() : null,
                    suggestedBen != null ? suggestedBen.getName() : null,
                    tx.getLinkedTransactionId(),
                    linkedInfo != null ? linkedInfo.budgetId() : null,
                    existingBudgetMonths.contains(competenceMonth),
                    tx.isDeletedAtProvider()
            ));
        }

        for (CreditCardBill bill : bills) {
            BankAccount account = accountsById.get(bill.getBankAccountId());
            if (account == null) {
                continue;
            }
            BankItem item = itemsById.get(account.getBankItemId());
            PluggyConnection conn = item != null ? connectionsById.get(item.getPluggyConnectionId()) : null;
            String competenceMonth = toCompetenceMonth(bill.getDueDate());
            if (safeFilter.competenceMonth() != null && !safeFilter.competenceMonth().isBlank()
                    && !safeFilter.competenceMonth().trim().equals(competenceMonth)) {
                continue;
            }
            String institutionName = item != null ? item.getConnectorName() : "Cartão";
            String billDesc = "Fatura " + account.displayName() + " (" + competenceMonth + ")";
            if (normalizedSearch != null && !matchesSearch(normalizedSearch, billDesc, account.displayName(), institutionName)) {
                continue;
            }

            Category suggestedCat = defaultCardCategoryId != null ? activeCategories.get(defaultCardCategoryId) : null;
            Beneficiary suggestedBen = resolveBeneficiary(account, conn, activeBeneficiaries);
            LinkedBudgetInfo linkedInfo = bill.getLinkedTransactionId() != null ? linkedBudgetByTxId.get(bill.getLinkedTransactionId()) : null;

            results.add(new InboxItemView(
                    InboxSourceType.CREDIT_CARD_BILL,
                    bill.getId(),
                    account.getId(),
                    account.displayName(),
                    institutionName,
                    TransactionType.EXPENSE,
                    billDesc,
                    billDesc.length() > 140 ? billDesc.substring(0, 140) : billDesc,
                    bill.getTotalAmount(),
                    bill.getDueDate(),
                    competenceMonth,
                    bill.getInboxStatus(),
                    bill.targetTransactionStatus(),
                    null,
                    bill.getStatus(),
                    io.github.tiaggofg.lumo.domain.openfinance.InboxHeuristicHint.NONE,
                    PLUGGY_CREDIT_CARD_PAYMENT_CATEGORY,
                    "Fatura de Cartão",
                    suggestedCat != null ? suggestedCat.getId() : null,
                    suggestedCat != null ? suggestedCat.getName() : null,
                    suggestedBen != null ? suggestedBen.getId() : null,
                    suggestedBen != null ? suggestedBen.getName() : null,
                    bill.getLinkedTransactionId(),
                    linkedInfo != null ? linkedInfo.budgetId() : null,
                    existingBudgetMonths.contains(competenceMonth),
                    false
            ));
        }

        results.sort(Comparator
                .comparing(InboxItemView::referenceDate, Comparator.reverseOrder())
                .thenComparing(InboxItemView::description, String.CASE_INSENSITIVE_ORDER));

        return new InboxPageView(pendingCount, results);
    }

    @Override
    public long countPendingInboxItems() {
        Long txPending = entityManager.createQuery(
                        "SELECT COUNT(t) FROM BankTransactionJpaEntity t WHERE t.inboxStatus = :status AND t.deletedAtProvider = false",
                        Long.class
                )
                .setParameter("status", InboxStatus.PENDING_REVIEW)
                .getSingleResult();
        Long billPending = entityManager.createQuery(
                        "SELECT COUNT(b) FROM CreditCardBillJpaEntity b WHERE b.inboxStatus = :status",
                        Long.class
                )
                .setParameter("status", InboxStatus.PENDING_REVIEW)
                .getSingleResult();
        return (txPending != null ? txPending : 0L) + (billPending != null ? billPending : 0L);
    }

    @Override
    public List<CategoryMappingView> listCategoryMappings(String searchOrNull) {
        String normalizedSearch = normalizeSearch(searchOrNull);
        List<PluggyCategory> pluggyCategories = entityManager.createQuery(
                        "SELECT c FROM PluggyCategoryJpaEntity c ORDER BY c.descriptionTranslated ASC",
                        PluggyCategoryJpaEntity.class
                )
                .getResultStream()
                .map(PluggyCategoryJpaEntity::toDomain)
                .toList();

        Map<String, UUID> mappingsByPluggyCat = loadCategoryMappingsMap();
        Map<UUID, Category> activeCategories = loadActiveCategoriesById();

        List<CategoryMappingView> views = new ArrayList<>();
        for (PluggyCategory cat : pluggyCategories) {
            UUID lumoCatId = mappingsByPluggyCat.get(cat.id());
            Category lumoCat = lumoCatId != null ? activeCategories.get(lumoCatId) : null;
            if (normalizedSearch != null && !matchesSearch(
                    normalizedSearch,
                    cat.descriptionTranslated(),
                    cat.description(),
                    lumoCat != null ? lumoCat.getName() : null
            )) {
                continue;
            }
            views.add(new CategoryMappingView(
                    cat.id(),
                    cat.description(),
                    cat.descriptionTranslated(),
                    cat.parentId(),
                    lumoCat != null ? lumoCat.getId() : null,
                    lumoCat != null ? lumoCat.getName() : null,
                    lumoCat != null ? lumoCat.getType() : null
            ));
        }
        return views;
    }

    @Override
    public List<ReconciliationCandidateScorer.BudgetTransactionCandidate> findBudgetTransactionCandidates(String competenceMonth) {
        CompetenceMonth.parse(competenceMonth);
        List<MonthlyBudgetJpaEntity> budgets = entityManager.createQuery(
                        "SELECT b FROM MonthlyBudgetJpaEntity b WHERE b.competenceMonth = :cm",
                        MonthlyBudgetJpaEntity.class
                )
                .setParameter("cm", competenceMonth)
                .getResultList();
        if (budgets.isEmpty()) {
            return List.of();
        }
        UUID budgetId = budgets.getFirst().getId();
        return entityManager.createQuery(
                        "SELECT t FROM TransactionJpaEntity t WHERE t.monthlyBudgetId = :budgetId",
                        TransactionJpaEntity.class
                )
                .setParameter("budgetId", budgetId)
                .getResultStream()
                .map(TransactionJpaEntity::toDomain)
                .map(t -> new ReconciliationCandidateScorer.BudgetTransactionCandidate(
                        t.getId(),
                        t.getMonthlyBudgetId(),
                        t.getType(),
                        t.getDescription(),
                        t.getAmount().amount(),
                        t.getStatus(),
                        t.getDueDate(),
                        t.getCategoryId(),
                        t.getBeneficiaryId(),
                        t.getSourceRecurringTransactionId() != null
                ))
                .toList();
    }

    private List<BankTransaction> loadEligibleBankTransactions(InboxStatus statusFilter, UUID accountId) {
        StringBuilder jpql = new StringBuilder("SELECT t FROM BankTransactionJpaEntity t WHERE t.inboxStatus <> :notEligible");
        if (statusFilter != null) {
            jpql.append(" AND t.inboxStatus = :status");
        }
        if (accountId != null) {
            jpql.append(" AND t.bankAccountId = :accountId");
        }
        var query = entityManager.createQuery(jpql.toString(), BankTransactionJpaEntity.class)
                .setParameter("notEligible", InboxStatus.NOT_ELIGIBLE);
        if (statusFilter != null) {
            query.setParameter("status", statusFilter);
        }
        if (accountId != null) {
            query.setParameter("accountId", accountId);
        }
        return query.getResultStream().map(BankTransactionJpaEntity::toDomain).toList();
    }

    private List<CreditCardBill> loadEligibleBills(InboxStatus statusFilter, UUID accountId) {
        StringBuilder jpql = new StringBuilder("SELECT b FROM CreditCardBillJpaEntity b WHERE b.inboxStatus <> :notEligible");
        if (statusFilter != null) {
            jpql.append(" AND b.inboxStatus = :status");
        }
        if (accountId != null) {
            jpql.append(" AND b.bankAccountId = :accountId");
        }
        var query = entityManager.createQuery(jpql.toString(), CreditCardBillJpaEntity.class)
                .setParameter("notEligible", InboxStatus.NOT_ELIGIBLE);
        if (statusFilter != null) {
            query.setParameter("status", statusFilter);
        }
        if (accountId != null) {
            query.setParameter("accountId", accountId);
        }
        return query.getResultStream().map(CreditCardBillJpaEntity::toDomain).toList();
    }

    private Map<UUID, PluggyConnection> loadConnectionsById() {
        Map<UUID, PluggyConnection> map = new HashMap<>();
        entityManager.createQuery("SELECT c FROM PluggyConnectionJpaEntity c", PluggyConnectionJpaEntity.class)
                .getResultStream()
                .map(PluggyConnectionJpaEntity::toDomain)
                .forEach(c -> map.put(c.getId(), c));
        return map;
    }

    private Map<UUID, BankItem> loadItemsById() {
        Map<UUID, BankItem> map = new HashMap<>();
        entityManager.createQuery("SELECT i FROM BankItemJpaEntity i", BankItemJpaEntity.class)
                .getResultStream()
                .map(BankItemJpaEntity::toDomain)
                .forEach(i -> map.put(i.getId(), i));
        return map;
    }

    private List<BankAccount> loadAllAccounts() {
        return entityManager.createQuery("SELECT a FROM BankAccountJpaEntity a", BankAccountJpaEntity.class)
                .getResultStream()
                .map(BankAccountJpaEntity::toDomain)
                .toList();
    }

    private Map<UUID, BankAccount> loadAccountsById() {
        Map<UUID, BankAccount> map = new HashMap<>();
        loadAllAccounts().forEach(a -> map.put(a.getId(), a));
        return map;
    }

    private Map<UUID, Category> loadActiveCategoriesById() {
        Map<UUID, Category> map = new HashMap<>();
        entityManager.createQuery("SELECT c FROM CategoryJpaEntity c WHERE c.active = true", CategoryJpaEntity.class)
                .getResultStream()
                .map(CategoryJpaEntity::toDomain)
                .forEach(c -> map.put(c.getId(), c));
        return map;
    }

    private Map<UUID, Beneficiary> loadActiveBeneficiariesById() {
        Map<UUID, Beneficiary> map = new HashMap<>();
        entityManager.createQuery("SELECT b FROM BeneficiaryJpaEntity b WHERE b.active = true", BeneficiaryJpaEntity.class)
                .getResultStream()
                .map(BeneficiaryJpaEntity::toDomain)
                .forEach(b -> map.put(b.getId(), b));
        return map;
    }

    private Map<String, UUID> loadCategoryMappingsMap() {
        Map<String, UUID> map = new HashMap<>();
        entityManager.createQuery("SELECT m FROM PluggyCategoryMappingJpaEntity m", PluggyCategoryMappingJpaEntity.class)
                .getResultStream()
                .map(PluggyCategoryMappingJpaEntity::toDomain)
                .forEach(m -> map.put(m.pluggyCategoryId(), m.lumoCategoryId()));
        return map;
    }

    private Set<String> loadExistingBudgetMonths() {
        return new HashSet<>(entityManager.createQuery(
                "SELECT b.competenceMonth FROM MonthlyBudgetJpaEntity b",
                String.class
        ).getResultList());
    }

    private Map<UUID, LinkedBudgetInfo> loadLinkedBudgetInfo(List<UUID> transactionIds) {
        if (transactionIds == null || transactionIds.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = entityManager.createQuery(
                        """
                        SELECT t.id, b.id, b.competenceMonth
                        FROM TransactionJpaEntity t
                        JOIN MonthlyBudgetJpaEntity b ON b.id = t.monthlyBudgetId
                        WHERE t.id IN :ids
                        """,
                        Object[].class
                )
                .setParameter("ids", transactionIds)
                .getResultList();
        Map<UUID, LinkedBudgetInfo> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((UUID) row[0], new LinkedBudgetInfo((UUID) row[1], (String) row[2]));
        }
        return map;
    }

    private UUID resolveCreditCardCategoryId(Map<String, UUID> mappingsByPluggyCat, Map<UUID, Category> activeCategories) {
        UUID mapped = mappingsByPluggyCat.get(PLUGGY_CREDIT_CARD_PAYMENT_CATEGORY);
        if (mapped != null && activeCategories.containsKey(mapped)) {
            return mapped;
        }
        return activeCategories.values().stream()
                .filter(c -> c.getType() == TransactionType.EXPENSE
                        && normalizeSearch(c.getName()).contains("cartao"))
                .map(Category::getId)
                .findFirst()
                .orElse(null);
    }

    private Beneficiary resolveBeneficiary(
            BankAccount account,
            PluggyConnection conn,
            Map<UUID, Beneficiary> activeBeneficiaries
    ) {
        if (account.getDefaultBeneficiaryId() != null) {
            Beneficiary ben = activeBeneficiaries.get(account.getDefaultBeneficiaryId());
            if (ben != null) {
                return ben;
            }
        }
        if (conn != null && conn.getDefaultBeneficiaryId() != null) {
            return activeBeneficiaries.get(conn.getDefaultBeneficiaryId());
        }
        return null;
    }

    private Map<UUID, CreditCardBill> loadOpenBillsByAccountId() {
        List<CreditCardBill> openBills = entityManager.createQuery(
                        "SELECT b FROM CreditCardBillJpaEntity b WHERE b.status = :status ORDER BY b.dueDate DESC",
                        CreditCardBillJpaEntity.class
                )
                .setParameter("status", CreditCardBillStatus.OPEN)
                .getResultStream()
                .map(CreditCardBillJpaEntity::toDomain)
                .toList();
        Map<UUID, CreditCardBill> result = new HashMap<>();
        for (CreditCardBill bill : openBills) {
            result.putIfAbsent(bill.getBankAccountId(), bill);
        }
        return result;
    }

    private static String toCompetenceMonth(LocalDate date) {
        return String.format("%04d-%02d", date.getYear(), date.getMonthValue());
    }

    private static String normalizeSearch(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static boolean matchesSearch(String normalizedQuery, String... candidates) {
        for (String candidate : candidates) {
            if (candidate == null || candidate.isBlank()) {
                continue;
            }
            String normalizedCandidate = normalizeSearch(candidate);
            if (normalizedCandidate != null && normalizedCandidate.contains(normalizedQuery)) {
                return true;
            }
        }
        return false;
    }

    private record LinkedBudgetInfo(UUID budgetId, String competenceMonth) {
    }
}
