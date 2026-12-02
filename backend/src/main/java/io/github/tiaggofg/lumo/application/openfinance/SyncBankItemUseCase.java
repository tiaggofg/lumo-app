package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountSubtype;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionDirection;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxHeuristicClassifier;
import io.github.tiaggofg.lumo.domain.openfinance.InboxHeuristicHint;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.domain.shared.Money;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.Transaction;
import io.github.tiaggofg.lumo.domain.transaction.TransactionRepository;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import jakarta.inject.Inject;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Command
public class SyncBankItemUseCase implements AsyncItemSyncRunner {

    private final PluggyConnectionRepository connectionRepository;
    private final BankItemRepository bankItemRepository;
    private final BankAccountRepository bankAccountRepository;
    private final CreditCardBillRepository creditCardBillRepository;
    private final BankTransactionRepository bankTransactionRepository;
    private final TransactionRepository transactionRepository;
    private final PluggyClientPort pluggyClient;
    private final PluggyApiKeyCacheService apiKeyCache;
    private final OpenFinanceSettingsPort settings;
    private final Clock clock;
    private final InboxHeuristicClassifier heuristicClassifier = new InboxHeuristicClassifier();
    private final ConcurrentHashMap<UUID, Boolean> inFlightItems = new ConcurrentHashMap<>();

    @Inject
    public SyncBankItemUseCase(
            PluggyConnectionRepository connectionRepository,
            BankItemRepository bankItemRepository,
            BankAccountRepository bankAccountRepository,
            CreditCardBillRepository creditCardBillRepository,
            BankTransactionRepository bankTransactionRepository,
            TransactionRepository transactionRepository,
            PluggyClientPort pluggyClient,
            PluggyApiKeyCacheService apiKeyCache,
            OpenFinanceSettingsPort settings,
            Clock clock
    ) {
        this.connectionRepository = Objects.requireNonNull(connectionRepository);
        this.bankItemRepository = Objects.requireNonNull(bankItemRepository);
        this.bankAccountRepository = Objects.requireNonNull(bankAccountRepository);
        this.creditCardBillRepository = Objects.requireNonNull(creditCardBillRepository);
        this.bankTransactionRepository = Objects.requireNonNull(bankTransactionRepository);
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
        this.pluggyClient = Objects.requireNonNull(pluggyClient);
        this.apiKeyCache = Objects.requireNonNull(apiKeyCache);
        this.settings = Objects.requireNonNull(settings);
        this.clock = Objects.requireNonNull(clock);
    }

    public SyncSummary syncItem(UUID bankItemId, boolean allowRemoteRefresh) {
        BankItem item = bankItemRepository.findById(bankItemId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank item not found: " + bankItemId));
        PluggyConnection connection = connectionRepository.findById(item.getPluggyConnectionId())
                .orElseThrow(() -> new ResourceNotFoundException("Pluggy connection not found: " + item.getPluggyConnectionId()));
        return executeWithConcurrencyGuard(item, connection, allowRemoteRefresh);
    }

    @Override
    public void runAsyncItemSync(UUID connectionId, String externalItemId) {
        Optional<BankItem> itemOpt = bankItemRepository.findByPluggyConnectionIdAndExternalItemId(connectionId, externalItemId);
        if (itemOpt.isEmpty()) {
            return;
        }
        Optional<PluggyConnection> connOpt = connectionRepository.findById(connectionId);
        if (connOpt.isEmpty()) {
            return;
        }
        executeWithConcurrencyGuard(itemOpt.get(), connOpt.get(), false);
    }

    public void recordSyncFailure(UUID bankItemId, BankItemExecutionStatus status, String errorMessage) {
        bankItemRepository.findById(bankItemId).ifPresent(item -> {
            item.markSyncFailed(status, errorMessage, clock.instant());
            bankItemRepository.save(item);
        });
    }

    private SyncSummary executeWithConcurrencyGuard(BankItem item, PluggyConnection connection, boolean allowRemoteRefresh) {
        if (inFlightItems.putIfAbsent(item.getId(), Boolean.TRUE) != null) {
            throw new ResourceConflictException("Sincronização já está em andamento para este banco.");
        }
        try {
            return performSync(item, connection, allowRemoteRefresh);
        } finally {
            inFlightItems.remove(item.getId());
        }
    }

    private SyncSummary performSync(BankItem item, PluggyConnection connection, boolean allowRemoteRefresh) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(ZoneOffset.UTC).toLocalDate();
        boolean remoteTriggered = false;

        PluggyClientPort.PluggyItemPayload itemPayload;
        Duration cooldown = Duration.ofMinutes(Math.max(1, settings.remoteRefreshCooldownMinutes()));
        if (allowRemoteRefresh && item.canTriggerRemoteRefresh(now, cooldown)) {
            try {
                itemPayload = apiKeyCache.executeWithApiKey(connection, k -> pluggyClient.triggerItemRefresh(k, item.getExternalItemId()));
                item.recordRemoteTrigger(now);
                remoteTriggered = true;
            } catch (PluggyGatewayException ex) {
                if (ex.getHttpStatus() != 403) {
                    throw ex;
                }
                // Meu Pluggy proxy items forbid manual PATCH /items/{id}; fall back to reading latest synced data.
                itemPayload = apiKeyCache.executeWithApiKey(connection, k -> pluggyClient.getItem(k, item.getExternalItemId()));
            }
        } else {
            itemPayload = apiKeyCache.executeWithApiKey(connection, k -> pluggyClient.getItem(k, item.getExternalItemId()));
        }

        LocalDate dateFrom = resolveDateFrom(item, today);

        List<PluggyClientPort.PluggyAccountPayload> remoteAccounts = apiKeyCache.executeWithApiKey(
                connection, k -> pluggyClient.listAccounts(k, item.getExternalItemId())
        );

        int accountsSynced = 0;
        int txAdded = 0;
        int txUpdated = 0;
        int billsSynced = 0;
        List<BankTransaction> syncedBankTxs = new ArrayList<>();

        for (PluggyClientPort.PluggyAccountPayload remoteAcc : remoteAccounts) {
            if (remoteAcc.id() == null || remoteAcc.id().isBlank()) {
                continue;
            }
            BankAccount account = upsertAccount(item, connection, remoteAcc, now);
            accountsSynced++;

            if (account.isCreditCard()) {
                CardSyncCounters counters = syncCreditCardAccount(connection, account, dateFrom, today, now);
                billsSynced += counters.billsSynced();
                txAdded += counters.txAdded();
                txUpdated += counters.txUpdated();
            } else {
                TxSyncCounters counters = syncBankAccountTransactions(connection, account, dateFrom, now, syncedBankTxs);
                txAdded += counters.added();
                txUpdated += counters.updated();
            }
        }

        if (!syncedBankTxs.isEmpty()) {
            applyHeuristics(syncedBankTxs, now);
        }

        String rawStatus = itemPayload.executionStatus() != null ? itemPayload.executionStatus() : itemPayload.status();
        BankItemExecutionStatus execStatus = BankItemExecutionStatus.fromPluggy(rawStatus);
        item.markSyncSucceeded(itemPayload.connectorName(), itemPayload.connectorId(), execStatus, now);
        bankItemRepository.save(item);

        return new SyncSummary(
                item.getId(),
                item.getConnectorName(),
                remoteTriggered,
                accountsSynced,
                txAdded,
                txUpdated,
                billsSynced,
                now
        );
    }

    private LocalDate resolveDateFrom(BankItem item, LocalDate today) {
        if (item.getLastSyncedAt() == null) {
            return today.minusDays(Math.max(1, settings.initialSyncDays()));
        }
        LocalDate lastSyncDate = item.getLastSyncedAt().atZone(ZoneOffset.UTC).toLocalDate();
        return lastSyncDate.minusDays(Math.max(1, settings.incrementalOverlapDays()));
    }

    private BankAccount upsertAccount(
            BankItem item,
            PluggyConnection connection,
            PluggyClientPort.PluggyAccountPayload payload,
            Instant now
    ) {
        BankAccountType type = parseAccountType(payload.type(), payload.subtype());
        BankAccountSubtype subtype = parseAccountSubtype(payload.subtype(), type);
        Optional<BankAccount> existingOpt = bankAccountRepository
                .findByBankItemIdAndExternalAccountId(item.getId(), payload.id());

        if (existingOpt.isPresent()) {
            BankAccount existing = existingOpt.get();
            existing.updateFromSync(
                    payload.name(),
                    payload.number(),
                    payload.currencyCode(),
                    payload.balance(),
                    payload.creditLimit(),
                    payload.availableCreditLimit(),
                    payload.balanceCloseDate(),
                    payload.balanceDueDate(),
                    now
            );
            return bankAccountRepository.save(existing);
        }

        BankAccount created = BankAccount.create(
                item.getId(),
                payload.id(),
                type,
                subtype,
                payload.name(),
                payload.number(),
                payload.currencyCode(),
                payload.balance(),
                payload.creditLimit(),
                payload.availableCreditLimit(),
                payload.balanceCloseDate(),
                payload.balanceDueDate(),
                connection.getDefaultBeneficiaryId(),
                now
        );
        return bankAccountRepository.save(created);
    }

    private TxSyncCounters syncBankAccountTransactions(
            PluggyConnection connection,
            BankAccount account,
            LocalDate dateFrom,
            Instant now,
            List<BankTransaction> syncedCollector
    ) {
        int added = 0;
        int updated = 0;
        String cursor = null;
        int maxPages = Math.max(1, settings.maxTransactionPages());

        for (int page = 0; page < maxPages; page++) {
            final String currentCursor = cursor;
            PluggyClientPort.PluggyTransactionsPage txPage = apiKeyCache.executeWithApiKey(
                    connection,
                    k -> pluggyClient.listTransactionsV2(k, account.getExternalAccountId(), dateFrom, currentCursor)
            );
            for (PluggyClientPort.PluggyTransactionPayload payload : txPage.results()) {
                if (payload.id() == null || payload.id().isBlank() || payload.date() == null) {
                    continue;
                }
                UpsertTxResult result = upsertBankTransaction(account, null, payload, false, now);
                if (result.created()) {
                    added++;
                } else {
                    updated++;
                }
                syncedCollector.add(result.transaction());
            }
            cursor = txPage.nextAfterCursor();
            if (cursor == null || cursor.isBlank()) {
                break;
            }
        }
        return new TxSyncCounters(added, updated);
    }

    private CardSyncCounters syncCreditCardAccount(
            PluggyConnection connection,
            BankAccount account,
            LocalDate dateFrom,
            LocalDate today,
            Instant now
    ) {
        int billsSynced = 0;
        int txAdded = 0;
        int txUpdated = 0;

        List<PluggyClientPort.PluggyBillPayload> remoteBills = apiKeyCache.executeWithApiKey(
                connection, k -> pluggyClient.listBills(k, account.getExternalAccountId())
        );

        Map<String, CreditCardBill> billsByExternalId = new HashMap<>();
        List<CreditCardBill> syntheticOpenBills = new ArrayList<>(
                creditCardBillRepository.findSyntheticOpenBillsByBankAccountId(account.getId())
        );

        for (PluggyClientPort.PluggyBillPayload remoteBill : remoteBills) {
            if (remoteBill.id() == null || remoteBill.id().isBlank() || remoteBill.dueDate() == null) {
                continue;
            }
            CreditCardBillStatus status = parseBillStatus(remoteBill.status(), remoteBill.dueDate(), today);
            CreditCardBill bill = upsertRemoteBill(account, remoteBill, status, syntheticOpenBills, now);
            billsByExternalId.put(bill.getExternalBillId(), bill);
            billsSynced++;

            syncLinkedBudgetTransactionForBill(bill, today, now);

            List<PluggyClientPort.PluggyTransactionPayload> billTxs;
            try {
                billTxs = apiKeyCache.executeWithApiKey(
                        connection, k -> pluggyClient.listBillTransactions(k, remoteBill.id())
                );
            } catch (ResourceNotFoundException ignored) {
                billTxs = List.of();
            } catch (PluggyGatewayException ex) {
                if (ex.getHttpStatus() != 403) {
                    throw ex;
                }
                // Some Pluggy plans/connectors forbid GET /bills/{id}/transactions; /v2/transactions still returns billId.
                billTxs = List.of();
            }
            for (PluggyClientPort.PluggyTransactionPayload txPayload : billTxs) {
                if (txPayload.id() == null || txPayload.id().isBlank() || txPayload.date() == null) {
                    continue;
                }
                UpsertTxResult res = upsertBankTransaction(account, bill.getId(), txPayload, true, now);
                if (res.created()) {
                    txAdded++;
                } else {
                    txUpdated++;
                }
            }
        }

        // Fetch /v2/transactions to capture open bill purchases (billId == null)
        List<PluggyClientPort.PluggyTransactionPayload> openBillPayloads = new ArrayList<>();
        String cursor = null;
        int maxPages = Math.max(1, settings.maxTransactionPages());
        for (int page = 0; page < maxPages; page++) {
            final String currentCursor = cursor;
            PluggyClientPort.PluggyTransactionsPage txPage = apiKeyCache.executeWithApiKey(
                    connection,
                    k -> pluggyClient.listTransactionsV2(k, account.getExternalAccountId(), dateFrom, currentCursor)
            );
            for (PluggyClientPort.PluggyTransactionPayload payload : txPage.results()) {
                if (payload.id() == null || payload.id().isBlank() || payload.date() == null) {
                    continue;
                }
                if (payload.billId() != null && billsByExternalId.containsKey(payload.billId())) {
                    CreditCardBill matchedBill = billsByExternalId.get(payload.billId());
                    UpsertTxResult res = upsertBankTransaction(account, matchedBill.getId(), payload, true, now);
                    if (res.created()) {
                        txAdded++;
                    } else {
                        txUpdated++;
                    }
                } else {
                    openBillPayloads.add(payload);
                }
            }
            cursor = txPage.nextAfterCursor();
            if (cursor == null || cursor.isBlank()) {
                break;
            }
        }

        // Consolidate synthetic OPEN bill if applicable
        LocalDate openDueDate = resolveOpenBillDueDate(account.getBalanceDueDate(), today);

        List<PluggyClientPort.PluggyTransactionPayload> currentCyclePayloads = new ArrayList<>();
        List<PluggyClientPort.PluggyTransactionPayload> futureCyclePayloads = new ArrayList<>();
        for (PluggyClientPort.PluggyTransactionPayload payload : openBillPayloads) {
            if (payload.date() != null && payload.date().isAfter(openDueDate)) {
                futureCyclePayloads.add(payload);
            } else {
                currentCyclePayloads.add(payload);
            }
        }

        boolean closedBillExistsForDueDate = billsByExternalId.values().stream()
                .anyMatch(b -> b.getStatus() != CreditCardBillStatus.OPEN
                        && Math.abs(ChronoUnit.DAYS.between(b.getDueDate(), openDueDate)) <= 5);

        BigDecimal openTotal = resolveOpenBillTotal(account, currentCyclePayloads, futureCyclePayloads);
        if (!closedBillExistsForDueDate && (openTotal.signum() > 0 || !currentCyclePayloads.isEmpty())) {
            String syntheticExtId = CreditCardBill.syntheticOpenExternalId(openDueDate);
            Optional<CreditCardBill> existingOpen = creditCardBillRepository
                    .findByBankAccountIdAndExternalBillId(account.getId(), syntheticExtId);

            CreditCardBill openBill;
            if (existingOpen.isPresent()) {
                openBill = existingOpen.get();
                openBill.updateFromSync(
                        CreditCardBillStatus.OPEN,
                        openDueDate,
                        account.getBalanceCloseDate(),
                        openTotal,
                        account.isSyncToInbox(),
                        now
                );
                openBill = creditCardBillRepository.save(openBill);
            } else {
                openBill = creditCardBillRepository.save(CreditCardBill.create(
                        account.getId(),
                        syntheticExtId,
                        CreditCardBillStatus.OPEN,
                        openDueDate,
                        account.getBalanceCloseDate(),
                        openTotal,
                        account.isSyncToInbox(),
                        now
                ));
            }
            billsSynced++;
            syncLinkedBudgetTransactionForBill(openBill, today, now);

            for (PluggyClientPort.PluggyTransactionPayload payload : currentCyclePayloads) {
                UpsertTxResult res = upsertBankTransaction(account, openBill.getId(), payload, true, now);
                if (res.created()) {
                    txAdded++;
                } else {
                    txUpdated++;
                }
            }
        }

        for (PluggyClientPort.PluggyTransactionPayload payload : futureCyclePayloads) {
            UpsertTxResult res = upsertBankTransaction(account, null, payload, true, now);
            if (res.created()) {
                txAdded++;
            } else {
                txUpdated++;
            }
        }

        return new CardSyncCounters(billsSynced, txAdded, txUpdated);
    }

    private static LocalDate resolveOpenBillDueDate(LocalDate accountBalanceDueDate, LocalDate today) {
        if (accountBalanceDueDate == null) {
            return today.plusMonths(1).withDayOfMonth(Math.min(10, today.plusMonths(1).lengthOfMonth()));
        }
        LocalDate candidate = accountBalanceDueDate;
        while (candidate.isBefore(today)) {
            candidate = candidate.plusMonths(1);
        }
        return candidate;
    }

    private CreditCardBill upsertRemoteBill(
            BankAccount account,
            PluggyClientPort.PluggyBillPayload remoteBill,
            CreditCardBillStatus status,
            List<CreditCardBill> syntheticOpenBills,
            Instant now
    ) {
        Optional<CreditCardBill> existingByExtId = creditCardBillRepository
                .findByBankAccountIdAndExternalBillId(account.getId(), remoteBill.id());
        if (existingByExtId.isPresent()) {
            CreditCardBill existing = existingByExtId.get();
            existing.updateFromSync(
                    status,
                    remoteBill.dueDate(),
                    remoteBill.closeDate(),
                    remoteBill.totalAmount(),
                    account.isSyncToInbox(),
                    now
            );
            return creditCardBillRepository.save(existing);
        }

        // Check for synthetic OPEN:* bill to promote in-place
        CreditCardBill matchingOpen = syntheticOpenBills.stream()
                .filter(b -> Math.abs(ChronoUnit.DAYS.between(b.getDueDate(), remoteBill.dueDate())) <= 5)
                .findFirst()
                .orElse(null);

        if (matchingOpen != null) {
            syntheticOpenBills.remove(matchingOpen);
            matchingOpen.promoteOpenToClosed(
                    remoteBill.id(),
                    status,
                    remoteBill.dueDate(),
                    remoteBill.closeDate(),
                    remoteBill.totalAmount(),
                    account.isSyncToInbox(),
                    now
            );
            return creditCardBillRepository.save(matchingOpen);
        }

        CreditCardBill created = CreditCardBill.create(
                account.getId(),
                remoteBill.id(),
                status,
                remoteBill.dueDate(),
                remoteBill.closeDate(),
                remoteBill.totalAmount(),
                account.isSyncToInbox(),
                now
        );
        return creditCardBillRepository.save(created);
    }

    private void syncLinkedBudgetTransactionForBill(CreditCardBill bill, LocalDate today, Instant now) {
        if (bill.getLinkedTransactionId() == null || bill.getTotalAmount().signum() <= 0) {
            return;
        }
        Optional<Transaction> txOpt = transactionRepository.findById(bill.getLinkedTransactionId());
        if (txOpt.isEmpty()) {
            return;
        }
        Transaction tx = txOpt.get();
        // OF-22: NEVER mutate a SETTLED transaction; only update ESTIMATED transactions
        if (tx.getStatus() != TransactionStatus.ESTIMATED) {
            return;
        }
        TransactionStatus nextStatus = bill.getStatus() == CreditCardBillStatus.OPEN
                ? TransactionStatus.ESTIMATED
                : TransactionStatus.PENDING;

        if (nextStatus == TransactionStatus.PENDING) {
            tx.confirmEstimate(Money.positive(bill.getTotalAmount()), TransactionStatus.PENDING, null, today, now);
        } else {
            tx.updateDetails(
                    tx.getType(),
                    tx.getDescription(),
                    Money.positive(bill.getTotalAmount()),
                    TransactionStatus.ESTIMATED,
                    bill.getDueDate(),
                    null,
                    tx.getNotes(),
                    tx.getCategoryId(),
                    tx.getBeneficiaryId(),
                    tx.getOriginId(),
                    today,
                    now
            );
        }
        transactionRepository.save(tx);
    }

    private UpsertTxResult upsertBankTransaction(
            BankAccount account,
            UUID creditCardBillId,
            PluggyClientPort.PluggyTransactionPayload payload,
            boolean isCreditCard,
            Instant now
    ) {
        BankTransactionDirection direction = parseDirection(payload.type(), payload.amount());
        BankTransactionStatus status = parseTxStatus(payload.status());
        Optional<BankTransaction> existingOpt = bankTransactionRepository
                .findByBankAccountIdAndExternalTransactionId(account.getId(), payload.id());

        if (existingOpt.isPresent()) {
            BankTransaction existing = existingOpt.get();
            UUID effectiveBillId = isCreditCard ? creditCardBillId : existing.getCreditCardBillId();
            existing.updateFromSync(
                    effectiveBillId,
                    direction,
                    status,
                    payload.date(),
                    payload.description(),
                    payload.merchantName(),
                    payload.amount(),
                    payload.categoryId(),
                    payload.categoryName(),
                    payload.installmentNumber(),
                    payload.totalInstallments(),
                    isCreditCard,
                    account.isSyncToInbox(),
                    now
            );
            return new UpsertTxResult(bankTransactionRepository.save(existing), false);
        }

        BankTransaction created = BankTransaction.create(
                account.getId(),
                creditCardBillId,
                payload.id(),
                direction,
                status,
                payload.date(),
                payload.description(),
                payload.merchantName(),
                payload.amount(),
                payload.categoryId(),
                payload.categoryName(),
                payload.installmentNumber(),
                payload.totalInstallments(),
                isCreditCard,
                account.isSyncToInbox(),
                now
        );
        return new UpsertTxResult(bankTransactionRepository.save(created), true);
    }

    private void applyHeuristics(List<BankTransaction> syncedBankTxs, Instant now) {
        LocalDate minDate = syncedBankTxs.stream().map(BankTransaction::getTransactionDate).min(LocalDate::compareTo).orElseThrow();
        LocalDate maxDate = syncedBankTxs.stream().map(BankTransaction::getTransactionDate).max(LocalDate::compareTo).orElseThrow();
        List<BankTransaction> peers = bankTransactionRepository.findBankAccountTransactionsBetween(
                minDate.minusDays(2), maxDate.plusDays(2)
        );
        List<CreditCardBill> bills = creditCardBillRepository.findAll();

        for (BankTransaction tx : syncedBankTxs) {
            InboxHeuristicHint hint = heuristicClassifier.classify(tx, peers, bills);
            if (hint != tx.getHeuristicHint()) {
                tx.updateHeuristicHint(hint, now);
                bankTransactionRepository.save(tx);
            }
        }
    }

    private BigDecimal resolveOpenBillTotal(
            BankAccount account,
            List<PluggyClientPort.PluggyTransactionPayload> currentCycleTxs,
            List<PluggyClientPort.PluggyTransactionPayload> futureCycleTxs
    ) {
        if (account.getBalance() != null && account.getBalance().signum() > 0) {
            BigDecimal futureInstallmentsSum = sumNetDebits(futureCycleTxs);
            if (futureInstallmentsSum.signum() > 0) {
                BigDecimal currentCycleBalance = account.getBalance().subtract(futureInstallmentsSum);
                return currentCycleBalance.signum() > 0 ? currentCycleBalance : BigDecimal.ZERO;
            }
            return account.getBalance();
        }
        return sumNetDebits(currentCycleTxs);
    }

    private BigDecimal sumNetDebits(List<PluggyClientPort.PluggyTransactionPayload> txs) {
        BigDecimal sum = BigDecimal.ZERO;
        for (PluggyClientPort.PluggyTransactionPayload tx : txs) {
            if (tx.amount() == null) {
                continue;
            }
            BankTransactionDirection dir = parseDirection(tx.type(), tx.amount());
            BigDecimal abs = tx.amount().abs();
            sum = dir == BankTransactionDirection.DEBIT ? sum.add(abs) : sum.subtract(abs);
        }
        return sum.signum() > 0 ? sum : BigDecimal.ZERO;
    }

    private static BankAccountType parseAccountType(String type, String subtype) {
        if ("CREDIT".equalsIgnoreCase(type) || "CREDIT_CARD".equalsIgnoreCase(subtype)) {
            return BankAccountType.CREDIT;
        }
        return BankAccountType.BANK;
    }

    private static BankAccountSubtype parseAccountSubtype(String subtype, BankAccountType type) {
        if (type == BankAccountType.CREDIT || "CREDIT_CARD".equalsIgnoreCase(subtype)) {
            return BankAccountSubtype.CREDIT_CARD;
        }
        if ("SAVINGS_ACCOUNT".equalsIgnoreCase(subtype)) {
            return BankAccountSubtype.SAVINGS_ACCOUNT;
        }
        return BankAccountSubtype.CHECKING_ACCOUNT;
    }

    private static CreditCardBillStatus parseBillStatus(String rawStatus, LocalDate dueDate, LocalDate today) {
        if (rawStatus != null && !rawStatus.isBlank()) {
            String norm = rawStatus.trim().toUpperCase(Locale.ROOT);
            if (norm.contains("PAID")) {
                return CreditCardBillStatus.PAID;
            }
            if (norm.contains("OPEN")) {
                return CreditCardBillStatus.OPEN;
            }
            if (norm.contains("CLOSED")) {
                return CreditCardBillStatus.CLOSED;
            }
        }
        return dueDate.isBefore(today) ? CreditCardBillStatus.PAID : CreditCardBillStatus.CLOSED;
    }

    private static BankTransactionDirection parseDirection(String type, BigDecimal amount) {
        if ("CREDIT".equalsIgnoreCase(type)) {
            return BankTransactionDirection.CREDIT;
        }
        if ("DEBIT".equalsIgnoreCase(type)) {
            return BankTransactionDirection.DEBIT;
        }
        return (amount != null && amount.signum() > 0) ? BankTransactionDirection.CREDIT : BankTransactionDirection.DEBIT;
    }

    private static BankTransactionStatus parseTxStatus(String status) {
        if ("PENDING".equalsIgnoreCase(status)) {
            return BankTransactionStatus.PENDING;
        }
        return BankTransactionStatus.POSTED;
    }

    private record TxSyncCounters(int added, int updated) {
    }

    private record CardSyncCounters(int billsSynced, int txAdded, int txUpdated) {
    }

    private record UpsertTxResult(BankTransaction transaction, boolean created) {
    }

    public record SyncSummary(
            UUID bankItemId,
            String connectorName,
            boolean remoteRefreshTriggered,
            int accountsSynced,
            int transactionsAdded,
            int transactionsUpdated,
            int billsSynced,
            Instant syncedAt
    ) {
    }
}
