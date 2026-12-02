package io.github.tiaggofg.lumo.application.openfinance;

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
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.domain.shared.Money;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.github.tiaggofg.lumo.domain.transaction.Transaction;
import io.github.tiaggofg.lumo.domain.transaction.TransactionRepository;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SyncBankItemUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private PluggyConnectionRepository connectionRepository;
    private BankItemRepository bankItemRepository;
    private BankAccountRepository bankAccountRepository;
    private CreditCardBillRepository creditCardBillRepository;
    private BankTransactionRepository bankTransactionRepository;
    private TransactionRepository transactionRepository;
    private PluggyClientPort pluggyClient;
    private SecretCipherPort secretCipher;
    private OpenFinanceSettingsPort settings;
    private PluggyApiKeyCacheService apiKeyCache;
    private SyncBankItemUseCase useCase;
    private SyncAllBankItemsUseCase syncAllUseCase;

    private PluggyConnection conn;
    private BankItem item;

    @BeforeEach
    void setUp() {
        connectionRepository = mock(PluggyConnectionRepository.class);
        bankItemRepository = mock(BankItemRepository.class);
        bankAccountRepository = mock(BankAccountRepository.class);
        creditCardBillRepository = mock(CreditCardBillRepository.class);
        bankTransactionRepository = mock(BankTransactionRepository.class);
        transactionRepository = mock(TransactionRepository.class);
        pluggyClient = mock(PluggyClientPort.class);
        secretCipher = mock(SecretCipherPort.class);
        settings = mock(OpenFinanceSettingsPort.class);

        when(settings.initialSyncDays()).thenReturn(90);
        when(settings.incrementalOverlapDays()).thenReturn(7);
        when(settings.remoteRefreshCooldownMinutes()).thenReturn(5);
        when(settings.maxTransactionPages()).thenReturn(20);
        when(secretCipher.decrypt(any())).thenReturn("plain-secret");

        when(bankItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bankAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(creditCardBillRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bankTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bankTransactionRepository.findBankAccountTransactionsBetween(any(), any())).thenReturn(List.of());
        when(creditCardBillRepository.findAll()).thenReturn(List.of());
        when(creditCardBillRepository.findSyntheticOpenBillsByBankAccountId(any())).thenReturn(List.of());

        conn = PluggyConnection.create("Família", UUID.randomUUID(), "v1:sec", null, null, NOW);
        item = BankItem.create(conn.getId(), "ext-item-1", 201, "Nubank", BankItemExecutionStatus.CREATED, NOW);

        when(connectionRepository.findById(conn.getId())).thenReturn(Optional.of(conn));
        when(bankItemRepository.findById(item.getId())).thenReturn(Optional.of(item));
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("api-key-1");
        when(pluggyClient.getItem("api-key-1", "ext-item-1")).thenReturn(
                new PluggyClientPort.PluggyItemPayload("ext-item-1", 201, "Nubank", "UPDATED", "SUCCESS", null)
        );
        when(pluggyClient.triggerItemRefresh("api-key-1", "ext-item-1")).thenReturn(
                new PluggyClientPort.PluggyItemPayload("ext-item-1", 201, "Nubank", "UPDATING", "SUCCESS", null)
        );
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of());

        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        apiKeyCache = new PluggyApiKeyCacheService(pluggyClient, secretCipher, clock);
        useCase = new SyncBankItemUseCase(
                connectionRepository, bankItemRepository, bankAccountRepository,
                creditCardBillRepository, bankTransactionRepository, transactionRepository,
                pluggyClient, apiKeyCache, settings, clock
        );
        syncAllUseCase = new SyncAllBankItemsUseCase(bankItemRepository, useCase);
    }

    @Test
    void shouldPaginateTransactionsV2UsingAfterCursorAcrossMultiplePages() {
        var remoteAcc = new PluggyClientPort.PluggyAccountPayload(
                "acc-1", "BANK", "CHECKING_ACCOUNT", "Conta", "0001", "BRL",
                new BigDecimal("1000.00"), null, null, null, null
        );
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(remoteAcc));
        when(pluggyClient.listTransactionsV2("api-key-1", "acc-1", TODAY.minusDays(90), null))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(
                        List.of(txPayload("tx-1", "Supermercado", "-100.00", "DEBIT", "POSTED", TODAY, null)),
                        "cursor-2"
                ));
        when(pluggyClient.listTransactionsV2("api-key-1", "acc-1", TODAY.minusDays(90), "cursor-2"))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(
                        List.of(txPayload("tx-2", "Salário", "5000.00", "CREDIT", "POSTED", TODAY, null)),
                        null
                ));

        var summary = useCase.syncItem(item.getId(), false);

        assertThat(summary.accountsSynced()).isEqualTo(1);
        assertThat(summary.transactionsAdded()).isEqualTo(2);
        assertThat(summary.transactionsUpdated()).isEqualTo(0);
        verify(pluggyClient).listTransactionsV2("api-key-1", "acc-1", TODAY.minusDays(90), null);
        verify(pluggyClient).listTransactionsV2("api-key-1", "acc-1", TODAY.minusDays(90), "cursor-2");
    }

    @Test
    void shouldRespectMaxTransactionPagesDefensiveCap() {
        when(settings.maxTransactionPages()).thenReturn(2);
        var remoteAcc = new PluggyClientPort.PluggyAccountPayload(
                "acc-1", "BANK", "CHECKING_ACCOUNT", "Conta", "0001", "BRL", BigDecimal.TEN, null, null, null, null
        );
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(remoteAcc));
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("acc-1"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(), "infinite-next"));

        useCase.syncItem(item.getId(), false);

        verify(pluggyClient, times(2)).listTransactionsV2(eq("api-key-1"), eq("acc-1"), any(), any());
    }

    @Test
    void shouldUse7DayOverlapWindowOnSubsequentSync() {
        item.markSyncSucceeded("Nubank", 201, BankItemExecutionStatus.UPDATED, NOW.minusSeconds(86400));
        var remoteAcc = new PluggyClientPort.PluggyAccountPayload(
                "acc-1", "BANK", "CHECKING_ACCOUNT", "Conta", "0001", "BRL", BigDecimal.TEN, null, null, null, null
        );
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(remoteAcc));
        when(pluggyClient.listTransactionsV2("api-key-1", "acc-1", TODAY.minusDays(8), null))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(), null));

        useCase.syncItem(item.getId(), false);

        verify(pluggyClient).listTransactionsV2("api-key-1", "acc-1", TODAY.minusDays(8), null);
    }

    @Test
    void shouldTriggerRemoteRefreshWhenAllowedAndOutsideCooldown() {
        var summary = useCase.syncItem(item.getId(), true);
        assertThat(summary.remoteRefreshTriggered()).isTrue();
        verify(pluggyClient).triggerItemRefresh("api-key-1", "ext-item-1");
    }

    @Test
    void shouldSkipRemoteRefreshWhenWithin5MinuteCooldown() {
        item.recordRemoteTrigger(NOW.minusSeconds(120));
        var summary = useCase.syncItem(item.getId(), true);
        assertThat(summary.remoteRefreshTriggered()).isFalse();
        verify(pluggyClient, never()).triggerItemRefresh(any(), any());
        verify(pluggyClient).getItem("api-key-1", "ext-item-1");
    }

    @Test
    void shouldRejectConcurrentManualSyncForSameItemWith409() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenAnswer(inv -> {
            entered.countDown();
            release.await(5, TimeUnit.SECONDS);
            return List.of();
        });

        Thread worker = new Thread(() -> useCase.syncItem(item.getId(), false));
        worker.start();
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();

        assertThatThrownBy(() -> useCase.syncItem(item.getId(), false))
                .isInstanceOf(ResourceConflictException.class);

        release.countDown();
        worker.join(5000);
    }

    @Test
    void shouldDeduplicateExistingTransactionsOnResync() {
        BankAccount existingAcc = BankAccount.create(
                item.getId(), "acc-1", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Conta", "0001", "BRL", BigDecimal.TEN, null, null, null, null, null, NOW
        );
        BankTransaction existingTx = BankTransaction.create(
                existingAcc.getId(), null, "tx-1", BankTransactionDirection.DEBIT, BankTransactionStatus.PENDING,
                TODAY, "Mercado", null, new BigDecimal("50.00"), null, null, null, null, false, true, NOW
        );
        when(bankAccountRepository.findByBankItemIdAndExternalAccountId(item.getId(), "acc-1"))
                .thenReturn(Optional.of(existingAcc));
        when(bankTransactionRepository.findByBankAccountIdAndExternalTransactionId(existingAcc.getId(), "tx-1"))
                .thenReturn(Optional.of(existingTx));
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyAccountPayload("acc-1", "BANK", "CHECKING_ACCOUNT", "Conta", "0001", "BRL", BigDecimal.TEN, null, null, null, null)
        ));
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("acc-1"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(
                        List.of(txPayload("tx-1", "Mercado", "-55.00", "DEBIT", "POSTED", TODAY, null)), null
                ));

        var summary = useCase.syncItem(item.getId(), false);

        assertThat(summary.transactionsAdded()).isEqualTo(0);
        assertThat(summary.transactionsUpdated()).isEqualTo(1);
        assertThat(existingTx.getBankStatus()).isEqualTo(BankTransactionStatus.POSTED);
        assertThat(existingTx.getAmount()).isEqualByComparingTo("55.00");
    }

    @Test
    void shouldSyncCreditCardClosedBillsAndConsolidateOpenBill() {
        var cardAcc = new PluggyClientPort.PluggyAccountPayload(
                "cc-1", "CREDIT", "CREDIT_CARD", "Nubank UV", "4321", "BRL",
                new BigDecimal("420.00"), new BigDecimal("10000.00"), new BigDecimal("9580.00"),
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12)
        );
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(cardAcc));
        when(pluggyClient.listBills("api-key-1", "cc-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyBillPayload("bill-nov", LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 5), new BigDecimal("800.00"), "PAID")
        ));
        when(pluggyClient.listBillTransactions("api-key-1", "bill-nov")).thenReturn(List.of(
                txPayload("btx-1", "Restaurante", "-800.00", "DEBIT", "POSTED", LocalDate.of(2026, 11, 1), "bill-nov")
        ));
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("cc-1"), any(), any())).thenReturn(
                new PluggyClientPort.PluggyTransactionsPage(List.of(
                        txPayload("open-tx-1", "Farmácia", "-420.00", "DEBIT", "POSTED", LocalDate.of(2026, 12, 1), null)
                ), null)
        );

        var summary = useCase.syncItem(item.getId(), false);

        assertThat(summary.billsSynced()).isEqualTo(2); // 1 closed/paid + 1 synthetic OPEN
        assertThat(summary.transactionsAdded()).isEqualTo(2);
    }

    @Test
    void shouldPromoteSyntheticOpenBillToClosedAndUpdateLinkedEstimatedTransaction() {
        BankAccount card = BankAccount.create(
                item.getId(), "cc-1", BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD,
                "Cartão", "4321", "BRL", BigDecimal.ZERO, new BigDecimal("5000"), new BigDecimal("5000"),
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12), null, NOW
        );
        Transaction linkedTx = Transaction.createManual(
                UUID.randomUUID(), TransactionType.EXPENSE, "Fatura Cartão",
                Money.positive(new BigDecimal("900.00")), TransactionStatus.ESTIMATED,
                LocalDate.of(2026, 12, 12), null, null, null, null, TODAY, NOW
        );
        CreditCardBill syntheticOpen = CreditCardBill.create(
                card.getId(), "OPEN:2026-12-12", CreditCardBillStatus.OPEN,
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 5), new BigDecimal("900.00"), true, NOW
        );
        syntheticOpen.markImported(linkedTx.getId(), NOW);

        when(bankAccountRepository.findByBankItemIdAndExternalAccountId(item.getId(), "cc-1")).thenReturn(Optional.of(card));
        when(creditCardBillRepository.findSyntheticOpenBillsByBankAccountId(card.getId())).thenReturn(List.of(syntheticOpen));
        when(transactionRepository.findById(linkedTx.getId())).thenReturn(Optional.of(linkedTx));
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyAccountPayload("cc-1", "CREDIT", "CREDIT_CARD", "Cartão", "4321", "BRL",
                        BigDecimal.ZERO, new BigDecimal("5000"), new BigDecimal("5000"),
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12))
        ));
        when(pluggyClient.listBills("api-key-1", "cc-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyBillPayload("real-bill-12", LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 5), new BigDecimal("1150.00"), "CLOSED")
        ));
        when(pluggyClient.listBillTransactions("api-key-1", "real-bill-12")).thenReturn(List.of());
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("cc-1"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(), null));

        useCase.syncItem(item.getId(), false);

        assertThat(syntheticOpen.getExternalBillId()).isEqualTo("real-bill-12");
        assertThat(syntheticOpen.getStatus()).isEqualTo(CreditCardBillStatus.CLOSED);
        assertThat(syntheticOpen.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        assertThat(linkedTx.getAmount().amount()).isEqualByComparingTo("1150.00");
        assertThat(linkedTx.getStatus()).isEqualTo(TransactionStatus.PENDING);
    }

    @Test
    void shouldNeverMutateSettledTransactionWhenOpenOrClosedBillUpdates() {
        BankAccount card = BankAccount.create(
                item.getId(), "cc-1", BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD,
                "Cartão", "4321", "BRL", new BigDecimal("1500.00"), new BigDecimal("5000"), new BigDecimal("3500"),
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12), null, NOW
        );
        Transaction settledTx = Transaction.createManual(
                UUID.randomUUID(), TransactionType.EXPENSE, "Fatura Paga",
                Money.positive(new BigDecimal("1000.00")), TransactionStatus.SETTLED,
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 10), null, null, null, TODAY, NOW
        );
        CreditCardBill openBill = CreditCardBill.create(
                card.getId(), "OPEN:2026-12-12", CreditCardBillStatus.OPEN,
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 5), new BigDecimal("1000.00"), true, NOW
        );
        openBill.markImported(settledTx.getId(), NOW);

        when(bankAccountRepository.findByBankItemIdAndExternalAccountId(item.getId(), "cc-1")).thenReturn(Optional.of(card));
        when(creditCardBillRepository.findByBankAccountIdAndExternalBillId(card.getId(), "OPEN:2026-12-12"))
                .thenReturn(Optional.of(openBill));
        when(transactionRepository.findById(settledTx.getId())).thenReturn(Optional.of(settledTx));
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyAccountPayload("cc-1", "CREDIT", "CREDIT_CARD", "Cartão", "4321", "BRL",
                        new BigDecimal("1500.00"), new BigDecimal("5000"), new BigDecimal("3500"),
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12))
        ));
        when(pluggyClient.listBills("api-key-1", "cc-1")).thenReturn(List.of());
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("cc-1"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(), null));

        useCase.syncItem(item.getId(), false);

        assertThat(settledTx.getAmount().amount()).isEqualByComparingTo("1000.00");
        assertThat(settledTx.getStatus()).isEqualTo(TransactionStatus.SETTLED);
        verify(transactionRepository, never()).save(settledTx);
    }

    @Test
    void shouldUpdateOpenBillLinkedEstimatedTransactionAmount() {
        BankAccount card = BankAccount.create(
                item.getId(), "cc-1", BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD,
                "Cartão", "4321", "BRL", new BigDecimal("1300.00"), new BigDecimal("5000"), new BigDecimal("3700"),
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12), null, NOW
        );
        Transaction estTx = Transaction.createManual(
                UUID.randomUUID(), TransactionType.EXPENSE, "Fatura Aberta",
                Money.positive(new BigDecimal("900.00")), TransactionStatus.ESTIMATED,
                LocalDate.of(2026, 12, 12), null, null, null, null, TODAY, NOW
        );
        CreditCardBill openBill = CreditCardBill.create(
                card.getId(), "OPEN:2026-12-12", CreditCardBillStatus.OPEN,
                LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 5), new BigDecimal("900.00"), true, NOW
        );
        openBill.markImported(estTx.getId(), NOW);

        when(bankAccountRepository.findByBankItemIdAndExternalAccountId(item.getId(), "cc-1")).thenReturn(Optional.of(card));
        when(creditCardBillRepository.findByBankAccountIdAndExternalBillId(card.getId(), "OPEN:2026-12-12"))
                .thenReturn(Optional.of(openBill));
        when(transactionRepository.findById(estTx.getId())).thenReturn(Optional.of(estTx));
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyAccountPayload("cc-1", "CREDIT", "CREDIT_CARD", "Cartão", "4321", "BRL",
                        new BigDecimal("1300.00"), new BigDecimal("5000"), new BigDecimal("3700"),
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12))
        ));
        when(pluggyClient.listBills("api-key-1", "cc-1")).thenReturn(List.of());
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("cc-1"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(), null));

        useCase.syncItem(item.getId(), false);

        assertThat(estTx.getAmount().amount()).isEqualByComparingTo("1300.00");
        assertThat(estTx.getStatus()).isEqualTo(TransactionStatus.ESTIMATED);
    }

    @Test
    void shouldIsolatePartialFailuresAcrossItemsInSyncAllActiveItems() {
        BankItem failingItem = BankItem.create(conn.getId(), "ext-fail", 202, "Itaú", BankItemExecutionStatus.UPDATED, NOW);
        when(bankItemRepository.findAllActive()).thenReturn(List.of(failingItem, item));
        when(bankItemRepository.findById(failingItem.getId())).thenReturn(Optional.of(failingItem));
        when(pluggyClient.getItem("api-key-1", "ext-fail")).thenThrow(new PluggyGatewayException(429, "Rate limit"));

        var result = syncAllUseCase.execute(false);

        assertThat(result.totalItems()).isEqualTo(2);
        assertThat(result.succeededCount()).isEqualTo(1);
        assertThat(result.failedCount()).isEqualTo(1);
        assertThat(failingItem.getExecutionStatus()).isEqualTo(BankItemExecutionStatus.ERROR);
        assertThat(failingItem.getLastErrorMessage()).contains("Rate limit");
    }

    @Test
    void shouldThrow404WhenSyncingUnknownBankItem() {
        UUID missing = UUID.randomUUID();
        when(bankItemRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> useCase.syncItem(missing, false)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldSilentlySkipAsyncSyncWhenItemNotRegistered() {
        when(bankItemRepository.findByPluggyConnectionIdAndExternalItemId(conn.getId(), "unknown"))
                .thenReturn(Optional.empty());
        useCase.runAsyncItemSync(conn.getId(), "unknown");
        verify(pluggyClient, never()).listAccounts(any(), any());
    }

    @Test
    void shouldFallbackGracefullyWhenPluggyReturns403OnRemoteRefreshAndBillTransactions() {
        when(pluggyClient.triggerItemRefresh("api-key-1", "ext-item-1"))
                .thenThrow(new PluggyGatewayException(403, "Forbidden"));
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyAccountPayload("cc-1", "CREDIT", "CREDIT_CARD", "Cartão", "4321", "BRL",
                        new BigDecimal("350.00"), new BigDecimal("5000"), new BigDecimal("4650"),
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12))
        ));
        when(pluggyClient.listBills("api-key-1", "cc-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyBillPayload("bill-1", LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 5),
                        new BigDecimal("350.00"), "CLOSED")
        ));
        when(pluggyClient.listBillTransactions("api-key-1", "bill-1"))
                .thenThrow(new PluggyGatewayException(403, "Forbidden"));
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("cc-1"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(
                        new PluggyClientPort.PluggyTransactionPayload(
                                "tx-cc-1", "Restaurante", "Restaurante", new BigDecimal("-350.00"),
                                "DEBIT", "POSTED", LocalDate.of(2026, 11, 2), null, null, "bill-1", 1, 1
                        )
                ), null));

        var summary = useCase.syncItem(item.getId(), true);

        assertThat(summary.remoteRefreshTriggered()).isFalse();
        assertThat(summary.billsSynced()).isEqualTo(2);
        assertThat(summary.transactionsAdded()).isEqualTo(1);
    }

    @Test
    void shouldCreateSyntheticOpenBillForNextMonthWhenAccountBalanceDueDateIsInThePast() {
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyAccountPayload("cc-itau", "CREDIT", "CREDIT_CARD", "ITAU VISA", "1234", "BRL",
                        new BigDecimal("2951.16"), new BigDecimal("2952.00"), new BigDecimal("0.84"),
                        null, LocalDate.of(2026, 11, 10))
        ));
        when(pluggyClient.listBills("api-key-1", "cc-itau")).thenReturn(List.of(
                new PluggyClientPort.PluggyBillPayload("bill-nov", LocalDate.of(2026, 11, 10), null,
                        new BigDecimal("516.28"), "PAID")
        ));
        when(pluggyClient.listBillTransactions("api-key-1", "bill-nov"))
                .thenThrow(new PluggyGatewayException(403, "Forbidden"));
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("cc-itau"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(), null));

        var summary = useCase.syncItem(item.getId(), false);

        assertThat(summary.billsSynced()).isEqualTo(2);
        verify(creditCardBillRepository).save(org.mockito.ArgumentMatchers.argThat(b ->
                b.getStatus() == CreditCardBillStatus.OPEN
                        && b.getDueDate().equals(LocalDate.of(2026, 12, 10))
                        && b.getTotalAmount().compareTo(new BigDecimal("2951.16")) == 0
        ));
    }

    @Test
    void shouldSubtractFutureInstallmentsFromAccountBalanceWhenCalculatingOpenBillTotal() {
        when(pluggyClient.listAccounts("api-key-1", "ext-item-1")).thenReturn(List.of(
                new PluggyClientPort.PluggyAccountPayload("cc-itau", "CREDIT", "CREDIT_CARD", "ITAU VISA", "1234", "BRL",
                        new BigDecimal("2951.16"), new BigDecimal("2952.00"), new BigDecimal("0.84"),
                        null, LocalDate.of(2026, 11, 10))
        ));
        when(pluggyClient.listBills("api-key-1", "cc-itau")).thenReturn(List.of(
                new PluggyClientPort.PluggyBillPayload("bill-nov", LocalDate.of(2026, 11, 10), null,
                        new BigDecimal("516.28"), "PAID")
        ));
        when(pluggyClient.listBillTransactions("api-key-1", "bill-nov"))
                .thenThrow(new PluggyGatewayException(403, "Forbidden"));
        when(pluggyClient.listTransactionsV2(eq("api-key-1"), eq("cc-itau"), any(), any()))
                .thenReturn(new PluggyClientPort.PluggyTransactionsPage(List.of(
                        new PluggyClientPort.PluggyTransactionPayload(
                                "tx-curr-1", "Compra Nov", "Loja", new BigDecimal("-161.35"),
                                "DEBIT", "PENDING", LocalDate.of(2026, 11, 28), null, null, null, 1, 5
                        ),
                        new PluggyClientPort.PluggyTransactionPayload(
                                "tx-fut-1", "Parcela Jan", "Loja", new BigDecimal("-523.90"),
                                "DEBIT", "PENDING", LocalDate.of(2026, 12, 31), null, null, null, 2, 5
                        ),
                        new PluggyClientPort.PluggyTransactionPayload(
                                "tx-fut-2", "Parcelas Fev+", "Loja", new BigDecimal("-1725.22"),
                                "DEBIT", "PENDING", LocalDate.of(2027, 1, 31), null, null, null, 3, 5
                        )
                ), null));

        var summary = useCase.syncItem(item.getId(), false);

        assertThat(summary.billsSynced()).isEqualTo(2);
        verify(creditCardBillRepository).save(org.mockito.ArgumentMatchers.argThat(b ->
                b.getStatus() == CreditCardBillStatus.OPEN
                        && b.getDueDate().equals(LocalDate.of(2026, 12, 10))
                        && b.getTotalAmount().compareTo(new BigDecimal("702.04")) == 0
        ));
    }

    @Test
    void shouldExecuteAsyncSyncForRegisteredItemWithoutRemoteTrigger() {
        when(bankItemRepository.findByPluggyConnectionIdAndExternalItemId(conn.getId(), "ext-item-1"))
                .thenReturn(Optional.of(item));
        useCase.runAsyncItemSync(conn.getId(), "ext-item-1");
        verify(pluggyClient).getItem("api-key-1", "ext-item-1");
        verify(pluggyClient, never()).triggerItemRefresh(any(), any());
    }

    @Test
    void shouldRecordSyncFailureExplicitly() {
        useCase.recordSyncFailure(item.getId(), BankItemExecutionStatus.OUTDATED, "Token expired");
        assertThat(item.getExecutionStatus()).isEqualTo(BankItemExecutionStatus.OUTDATED);
        assertThat(item.getLastErrorMessage()).isEqualTo("Token expired");
    }

    private PluggyClientPort.PluggyTransactionPayload txPayload(
            String id, String desc, String amount, String type, String status, LocalDate date, String billId
    ) {
        return new PluggyClientPort.PluggyTransactionPayload(
                id, desc, null, new BigDecimal(amount), type, status, date, null, null, billId, null, null
        );
    }
}
