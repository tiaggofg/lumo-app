package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.catalog.Beneficiary;
import io.github.tiaggofg.lumo.domain.catalog.BeneficiaryRepository;
import io.github.tiaggofg.lumo.domain.catalog.Category;
import io.github.tiaggofg.lumo.domain.catalog.CategoryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountSubtype;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionDirection;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategory;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMapping;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryMappingRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyCategoryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountAndCategoryMappingUseCasesTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private BankAccountRepository bankAccountRepository;
    private BankTransactionRepository bankTransactionRepository;
    private CreditCardBillRepository creditCardBillRepository;
    private BeneficiaryRepository beneficiaryRepository;
    private PluggyConnectionRepository connectionRepository;
    private PluggyCategoryRepository pluggyCategoryRepository;
    private PluggyCategoryMappingRepository mappingRepository;
    private CategoryRepository categoryRepository;
    private PluggyClientPort pluggyClient;
    private SecretCipherPort secretCipher;
    private OpenFinanceReadModelPort readModel;

    private UpdateBankAccountConfigUseCase updateAccountUseCase;
    private SyncPluggyCategoriesUseCase syncCategoriesUseCase;
    private ManagePluggyCategoryMappingUseCase mappingUseCase;

    @BeforeEach
    void setUp() {
        bankAccountRepository = mock(BankAccountRepository.class);
        bankTransactionRepository = mock(BankTransactionRepository.class);
        creditCardBillRepository = mock(CreditCardBillRepository.class);
        beneficiaryRepository = mock(BeneficiaryRepository.class);
        connectionRepository = mock(PluggyConnectionRepository.class);
        pluggyCategoryRepository = mock(PluggyCategoryRepository.class);
        mappingRepository = mock(PluggyCategoryMappingRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        pluggyClient = mock(PluggyClientPort.class);
        secretCipher = mock(SecretCipherPort.class);
        readModel = mock(OpenFinanceReadModelPort.class);

        when(bankAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(bankTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(creditCardBillRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(mappingRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(secretCipher.decrypt(any())).thenReturn("plain-secret");

        PluggyApiKeyCacheService apiKeyCache = new PluggyApiKeyCacheService(pluggyClient, secretCipher, CLOCK);
        updateAccountUseCase = new UpdateBankAccountConfigUseCase(
                bankAccountRepository, bankTransactionRepository, creditCardBillRepository, beneficiaryRepository, CLOCK
        );
        syncCategoriesUseCase = new SyncPluggyCategoriesUseCase(
                connectionRepository, pluggyCategoryRepository, pluggyClient, apiKeyCache, CLOCK
        );
        mappingUseCase = new ManagePluggyCategoryMappingUseCase(
                pluggyCategoryRepository, mappingRepository, categoryRepository, readModel, CLOCK
        );
    }

    @Test
    void shouldUpdateBankAccountConfigAndToggleTransactionEligibility() {
        BankAccount account = BankAccount.create(
                UUID.randomUUID(), "ext-1", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Conta", "0001", "BRL", BigDecimal.TEN, null, null, null, null, null, NOW
        );
        BankTransaction tx = BankTransaction.create(
                account.getId(), null, "tx-1", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 1), "Padaria", null, BigDecimal.TEN, null, null, null, null, false, true, NOW
        );
        UUID benId = UUID.randomUUID();
        when(bankAccountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(beneficiaryRepository.findById(benId)).thenReturn(Optional.of(Beneficiary.create("Tiago", NOW)));
        when(bankTransactionRepository.findByBankAccountId(account.getId())).thenReturn(List.of(tx));

        BankAccount updated = updateAccountUseCase.execute(account.getId(), "Conta Principal", benId, false);

        assertThat(updated.displayName()).isEqualTo("Conta Principal");
        assertThat(updated.getDefaultBeneficiaryId()).isEqualTo(benId);
        assertThat(tx.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
    }

    @Test
    void shouldUpdateCreditCardBillsEligibilityWhenCardSyncToInboxToggles() {
        BankAccount card = BankAccount.create(
                UUID.randomUUID(), "cc-1", BankAccountType.CREDIT, BankAccountSubtype.CREDIT_CARD,
                "Cartão", "4321", "BRL", BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ZERO, null, null, null, NOW
        );
        CreditCardBill bill = CreditCardBill.create(
                card.getId(), "OPEN:2026-12-10", CreditCardBillStatus.OPEN,
                LocalDate.of(2026, 12, 10), null, new BigDecimal("200.00"), true, NOW
        );
        when(bankAccountRepository.findById(card.getId())).thenReturn(Optional.of(card));
        when(creditCardBillRepository.findByBankAccountId(card.getId())).thenReturn(List.of(bill));

        updateAccountUseCase.execute(card.getId(), "UV", null, false);

        assertThat(bill.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
    }

    @Test
    void shouldThrow404WhenUpdatingMissingAccountOrBeneficiary() {
        UUID missing = UUID.randomUUID();
        when(bankAccountRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> updateAccountUseCase.execute(missing, "X", null, true))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldSyncPluggyCategoriesFromFirstActiveConnection() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "v1:s", null, null, NOW);
        when(connectionRepository.findAllActive()).thenReturn(List.of(conn));
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("k1");
        when(pluggyClient.listCategories("k1")).thenReturn(List.of(
                new PluggyClientPort.PluggyCategoryPayload("10010000", "Groceries", "Supermercados", "10000000"),
                new PluggyClientPort.PluggyCategoryPayload("11000000", "Transport", "Transporte", null)
        ));

        int count = syncCategoriesUseCase.execute();

        assertThat(count).isEqualTo(2);
        verify(pluggyCategoryRepository).saveAll(any());
    }

    @Test
    void shouldRejectSyncPluggyCategoriesWhenNoActiveConnection() {
        when(connectionRepository.findAllActive()).thenReturn(List.of());
        assertThatThrownBy(() -> syncCategoriesUseCase.execute())
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldUpsertMappingForActiveLumoCategory() {
        Category cat = Category.create("Supermercado", TransactionType.EXPENSE, "#4F46E5", "cart", NOW);
        when(pluggyCategoryRepository.findById("10010000"))
                .thenReturn(Optional.of(new PluggyCategory("10010000", "Groceries", "Supermercados", null, NOW)));
        when(categoryRepository.findById(cat.getId())).thenReturn(Optional.of(cat));

        PluggyCategoryMapping saved = mappingUseCase.upsert("10010000", cat.getId());
        assertThat(saved.lumoCategoryId()).isEqualTo(cat.getId());
    }

    @Test
    void shouldRejectMappingToInactiveLumoCategory() {
        Category inactive = Category.create("Antiga", TransactionType.EXPENSE, "#4F46E5", "tag", NOW);
        inactive.deactivate(NOW);
        when(pluggyCategoryRepository.findById("10010000"))
                .thenReturn(Optional.of(new PluggyCategory("10010000", "Groceries", "Supermercados", null, NOW)));
        when(categoryRepository.findById(inactive.getId())).thenReturn(Optional.of(inactive));

        assertThatThrownBy(() -> mappingUseCase.upsert("10010000", inactive.getId()))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldThrow404WhenMappingUnknownPluggyOrLumoCategory() {
        when(pluggyCategoryRepository.findById("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> mappingUseCase.upsert("missing", UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldDeleteMappingAndThrow404WhenMissing() {
        when(mappingRepository.deleteByPluggyCategoryId("10010000")).thenReturn(true);
        mappingUseCase.delete("10010000");

        when(mappingRepository.deleteByPluggyCategoryId("missing")).thenReturn(false);
        assertThatThrownBy(() -> mappingUseCase.delete("missing")).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldDelegateOverviewAndCardDetailQueriesToReadModel() {
        var overviewQuery = new GetOpenFinanceOverviewQuery(readModel);
        var cardQuery = new GetCreditCardDetailQuery(readModel);
        UUID accId = UUID.randomUUID();

        overviewQuery.execute();
        cardQuery.execute(accId, null, "uber");
        mappingUseCase.list("super");

        verify(readModel).getOverview();
        verify(readModel).getCreditCardDetail(accId, null, "uber");
        verify(readModel).listCategoryMappings("super");
    }
}
