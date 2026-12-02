package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.stereotype.AggregateRoot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public final class BankAccount implements AggregateRoot<UUID> {

    private static final int MAX_NAME_LENGTH = 140;
    private static final int MAX_CUSTOM_NAME_LENGTH = 80;
    private static final int MAX_MASK_LENGTH = 32;
    private static final int MAX_CURRENCY_LENGTH = 8;

    private final UUID id;
    private final UUID bankItemId;
    private final String externalAccountId;
    private final BankAccountType accountType;
    private final BankAccountSubtype subtype;
    private String name;
    private String customName;
    private String numberMask;
    private String currencyCode;
    private BigDecimal balance;
    private BigDecimal creditLimit;
    private BigDecimal availableCreditLimit;
    private LocalDate balanceCloseDate;
    private LocalDate balanceDueDate;
    private UUID defaultBeneficiaryId;
    private boolean syncToInbox;
    private final Instant createdAt;
    private Instant updatedAt;

    private BankAccount(
            UUID id,
            UUID bankItemId,
            String externalAccountId,
            BankAccountType accountType,
            BankAccountSubtype subtype,
            String name,
            String customName,
            String numberMask,
            String currencyCode,
            BigDecimal balance,
            BigDecimal creditLimit,
            BigDecimal availableCreditLimit,
            LocalDate balanceCloseDate,
            LocalDate balanceDueDate,
            UUID defaultBeneficiaryId,
            boolean syncToInbox,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        if (bankItemId == null) {
            throw new DomainValidationException("bankItemId", "Bank item id is required.");
        }
        this.bankItemId = bankItemId;
        if (externalAccountId == null || externalAccountId.isBlank()) {
            throw new DomainValidationException("externalAccountId", "External account id is required.");
        }
        this.externalAccountId = externalAccountId.trim();
        this.accountType = Objects.requireNonNull(accountType, "accountType must not be null");
        this.subtype = Objects.requireNonNull(subtype, "subtype must not be null");
        this.name = normalizeName(name);
        this.customName = validateCustomName(customName);
        this.numberMask = truncateNullable(numberMask, MAX_MASK_LENGTH);
        this.currencyCode = normalizeCurrency(currencyCode);
        this.balance = normalizeMoney(balance != null ? balance : BigDecimal.ZERO);
        this.creditLimit = normalizeNullableMoney(creditLimit);
        this.availableCreditLimit = normalizeNullableMoney(availableCreditLimit);
        this.balanceCloseDate = balanceCloseDate;
        this.balanceDueDate = balanceDueDate;
        this.defaultBeneficiaryId = defaultBeneficiaryId;
        this.syncToInbox = syncToInbox;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static BankAccount create(
            UUID bankItemId,
            String externalAccountId,
            BankAccountType accountType,
            BankAccountSubtype subtype,
            String name,
            String numberMask,
            String currencyCode,
            BigDecimal balance,
            BigDecimal creditLimit,
            BigDecimal availableCreditLimit,
            LocalDate balanceCloseDate,
            LocalDate balanceDueDate,
            UUID defaultBeneficiaryId,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        return new BankAccount(
                UUID.randomUUID(),
                bankItemId,
                externalAccountId,
                accountType,
                subtype,
                name,
                null,
                numberMask,
                currencyCode,
                balance,
                creditLimit,
                availableCreditLimit,
                balanceCloseDate,
                balanceDueDate,
                defaultBeneficiaryId,
                true,
                timestamp,
                timestamp
        );
    }

    public static BankAccount reconstitute(
            UUID id,
            UUID bankItemId,
            String externalAccountId,
            BankAccountType accountType,
            BankAccountSubtype subtype,
            String name,
            String customName,
            String numberMask,
            String currencyCode,
            BigDecimal balance,
            BigDecimal creditLimit,
            BigDecimal availableCreditLimit,
            LocalDate balanceCloseDate,
            LocalDate balanceDueDate,
            UUID defaultBeneficiaryId,
            boolean syncToInbox,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new BankAccount(
                id,
                bankItemId,
                externalAccountId,
                accountType,
                subtype,
                name,
                customName,
                numberMask,
                currencyCode,
                balance,
                creditLimit,
                availableCreditLimit,
                balanceCloseDate,
                balanceDueDate,
                defaultBeneficiaryId,
                syncToInbox,
                createdAt,
                updatedAt
        );
    }

    public void updateFromSync(
            String name,
            String numberMask,
            String currencyCode,
            BigDecimal balance,
            BigDecimal creditLimit,
            BigDecimal availableCreditLimit,
            LocalDate balanceCloseDate,
            LocalDate balanceDueDate,
            Instant now
    ) {
        this.name = normalizeName(name);
        this.numberMask = truncateNullable(numberMask, MAX_MASK_LENGTH);
        this.currencyCode = normalizeCurrency(currencyCode);
        this.balance = normalizeMoney(balance != null ? balance : BigDecimal.ZERO);
        this.creditLimit = normalizeNullableMoney(creditLimit);
        this.availableCreditLimit = normalizeNullableMoney(availableCreditLimit);
        this.balanceCloseDate = balanceCloseDate;
        this.balanceDueDate = balanceDueDate;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateConfig(String customName, UUID defaultBeneficiaryId, boolean syncToInbox, Instant now) {
        this.customName = validateCustomName(customName);
        this.defaultBeneficiaryId = defaultBeneficiaryId;
        this.syncToInbox = syncToInbox;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public String displayName() {
        return customName != null ? customName : name;
    }

    public boolean isCreditCard() {
        return accountType == BankAccountType.CREDIT || subtype == BankAccountSubtype.CREDIT_CARD;
    }

    private static String normalizeName(String value) {
        if (value == null || value.isBlank()) {
            return "Conta";
        }
        String trimmed = value.trim();
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH) : trimmed;
    }

    private static String validateCustomName(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_CUSTOM_NAME_LENGTH) {
            throw new DomainValidationException("customName", "Account custom name must not exceed " + MAX_CUSTOM_NAME_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static String normalizeCurrency(String value) {
        if (value == null || value.isBlank()) {
            return "BRL";
        }
        String trimmed = value.trim().toUpperCase();
        return trimmed.length() > MAX_CURRENCY_LENGTH ? trimmed.substring(0, MAX_CURRENCY_LENGTH) : trimmed;
    }

    private static String truncateNullable(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static BigDecimal normalizeMoney(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal normalizeNullableMoney(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public UUID getId() {
        return id;
    }

    public UUID getBankItemId() {
        return bankItemId;
    }

    public String getExternalAccountId() {
        return externalAccountId;
    }

    public BankAccountType getAccountType() {
        return accountType;
    }

    public BankAccountSubtype getSubtype() {
        return subtype;
    }

    public String getName() {
        return name;
    }

    public String getCustomName() {
        return customName;
    }

    public String getNumberMask() {
        return numberMask;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public BigDecimal getCreditLimit() {
        return creditLimit;
    }

    public BigDecimal getAvailableCreditLimit() {
        return availableCreditLimit;
    }

    public LocalDate getBalanceCloseDate() {
        return balanceCloseDate;
    }

    public LocalDate getBalanceDueDate() {
        return balanceDueDate;
    }

    public UUID getDefaultBeneficiaryId() {
        return defaultBeneficiaryId;
    }

    public boolean isSyncToInbox() {
        return syncToInbox;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
