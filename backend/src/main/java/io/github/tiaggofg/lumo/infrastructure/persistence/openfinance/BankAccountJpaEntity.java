package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountSubtype;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "bank_accounts")
public class BankAccountJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "bank_item_id", nullable = false)
    private UUID bankItemId;

    @Column(name = "external_account_id", nullable = false, length = 64)
    private String externalAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 16)
    private BankAccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "subtype", nullable = false, length = 32)
    private BankAccountSubtype subtype;

    @Column(name = "name", nullable = false, length = 140)
    private String name;

    @Column(name = "custom_name", length = 80)
    private String customName;

    @Column(name = "number_mask", length = 32)
    private String numberMask;

    @Column(name = "currency_code", nullable = false, length = 8)
    private String currencyCode;

    @Column(name = "balance", nullable = false, precision = 14, scale = 2)
    private BigDecimal balance;

    @Column(name = "credit_limit", precision = 14, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "available_credit_limit", precision = 14, scale = 2)
    private BigDecimal availableCreditLimit;

    @Column(name = "balance_close_date")
    private LocalDate balanceCloseDate;

    @Column(name = "balance_due_date")
    private LocalDate balanceDueDate;

    @Column(name = "default_beneficiary_id")
    private UUID defaultBeneficiaryId;

    @Column(name = "sync_to_inbox", nullable = false)
    private boolean syncToInbox;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BankAccountJpaEntity() {
    }

    public static BankAccountJpaEntity fromDomain(BankAccount domain) {
        BankAccountJpaEntity e = new BankAccountJpaEntity();
        e.id = domain.getId();
        e.bankItemId = domain.getBankItemId();
        e.externalAccountId = domain.getExternalAccountId();
        e.accountType = domain.getAccountType();
        e.subtype = domain.getSubtype();
        e.name = domain.getName();
        e.customName = domain.getCustomName();
        e.numberMask = domain.getNumberMask();
        e.currencyCode = domain.getCurrencyCode();
        e.balance = domain.getBalance();
        e.creditLimit = domain.getCreditLimit();
        e.availableCreditLimit = domain.getAvailableCreditLimit();
        e.balanceCloseDate = domain.getBalanceCloseDate();
        e.balanceDueDate = domain.getBalanceDueDate();
        e.defaultBeneficiaryId = domain.getDefaultBeneficiaryId();
        e.syncToInbox = domain.isSyncToInbox();
        e.createdAt = domain.getCreatedAt();
        e.updatedAt = domain.getUpdatedAt();
        return e;
    }

    public BankAccount toDomain() {
        return BankAccount.reconstitute(
                id, bankItemId, externalAccountId, accountType, subtype,
                name, customName, numberMask, currencyCode, balance,
                creditLimit, availableCreditLimit, balanceCloseDate, balanceDueDate,
                defaultBeneficiaryId, syncToInbox, createdAt, updatedAt
        );
    }

    public UUID getId() {
        return id;
    }
}
