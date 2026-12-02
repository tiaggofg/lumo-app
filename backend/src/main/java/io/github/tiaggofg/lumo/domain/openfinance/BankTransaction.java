package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.stereotype.AggregateRoot;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;
import io.github.tiaggofg.lumo.domain.transaction.TransactionType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public final class BankTransaction implements AggregateRoot<UUID> {

    public static final int MAX_SUGGESTED_DESCRIPTION_LENGTH = 140;
    private static final int MAX_RAW_DESCRIPTION_LENGTH = 500;
    private static final int MAX_MERCHANT_NAME_LENGTH = 200;

    private final UUID id;
    private final UUID bankAccountId;
    private UUID creditCardBillId;
    private final String externalTransactionId;
    private BankTransactionDirection direction;
    private BankTransactionStatus bankStatus;
    private LocalDate transactionDate;
    private String description;
    private String merchantName;
    private BigDecimal amount;
    private String pluggyCategoryId;
    private String pluggyCategoryName;
    private Integer installmentNumber;
    private Integer totalInstallments;
    private InboxHeuristicHint heuristicHint;
    private InboxStatus inboxStatus;
    private UUID linkedTransactionId;
    private boolean deletedAtProvider;
    private final Instant createdAt;
    private Instant updatedAt;

    private BankTransaction(
            UUID id,
            UUID bankAccountId,
            UUID creditCardBillId,
            String externalTransactionId,
            BankTransactionDirection direction,
            BankTransactionStatus bankStatus,
            LocalDate transactionDate,
            String description,
            String merchantName,
            BigDecimal amount,
            String pluggyCategoryId,
            String pluggyCategoryName,
            Integer installmentNumber,
            Integer totalInstallments,
            InboxHeuristicHint heuristicHint,
            InboxStatus inboxStatus,
            UUID linkedTransactionId,
            boolean deletedAtProvider,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        if (bankAccountId == null) {
            throw new DomainValidationException("bankAccountId", "Bank account id is required.");
        }
        this.bankAccountId = bankAccountId;
        this.creditCardBillId = creditCardBillId;
        if (externalTransactionId == null || externalTransactionId.isBlank()) {
            throw new DomainValidationException("externalTransactionId", "External transaction id is required.");
        }
        this.externalTransactionId = externalTransactionId.trim();
        this.direction = Objects.requireNonNull(direction, "direction must not be null");
        this.bankStatus = Objects.requireNonNull(bankStatus, "bankStatus must not be null");
        if (transactionDate == null) {
            throw new DomainValidationException("transactionDate", "Transaction date is required.");
        }
        this.transactionDate = transactionDate;
        this.description = normalizeRawDescription(description);
        this.merchantName = truncateNullable(merchantName, MAX_MERCHANT_NAME_LENGTH);
        this.amount = normalizePositiveAmount(amount);
        this.pluggyCategoryId = truncateNullable(pluggyCategoryId, 32);
        this.pluggyCategoryName = truncateNullable(pluggyCategoryName, 120);
        this.installmentNumber = installmentNumber;
        this.totalInstallments = totalInstallments;
        this.heuristicHint = heuristicHint != null ? heuristicHint : InboxHeuristicHint.NONE;
        this.inboxStatus = Objects.requireNonNull(inboxStatus, "inboxStatus must not be null");
        this.linkedTransactionId = linkedTransactionId;
        this.deletedAtProvider = deletedAtProvider;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static BankTransaction create(
            UUID bankAccountId,
            UUID creditCardBillId,
            String externalTransactionId,
            BankTransactionDirection direction,
            BankTransactionStatus bankStatus,
            LocalDate transactionDate,
            String description,
            String merchantName,
            BigDecimal rawAmount,
            String pluggyCategoryId,
            String pluggyCategoryName,
            Integer installmentNumber,
            Integer totalInstallments,
            boolean isCreditCardAccount,
            boolean syncToInbox,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        BigDecimal normalizedAmount = normalizePositiveAmount(rawAmount);
        InboxStatus initialStatus = resolveEligibleStatus(isCreditCardAccount, syncToInbox, normalizedAmount, false);
        return new BankTransaction(
                UUID.randomUUID(),
                bankAccountId,
                creditCardBillId,
                externalTransactionId,
                direction,
                bankStatus,
                transactionDate,
                description,
                merchantName,
                normalizedAmount,
                pluggyCategoryId,
                pluggyCategoryName,
                installmentNumber,
                totalInstallments,
                InboxHeuristicHint.NONE,
                initialStatus,
                null,
                false,
                timestamp,
                timestamp
        );
    }

    public static BankTransaction reconstitute(
            UUID id,
            UUID bankAccountId,
            UUID creditCardBillId,
            String externalTransactionId,
            BankTransactionDirection direction,
            BankTransactionStatus bankStatus,
            LocalDate transactionDate,
            String description,
            String merchantName,
            BigDecimal amount,
            String pluggyCategoryId,
            String pluggyCategoryName,
            Integer installmentNumber,
            Integer totalInstallments,
            InboxHeuristicHint heuristicHint,
            InboxStatus inboxStatus,
            UUID linkedTransactionId,
            boolean deletedAtProvider,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new BankTransaction(
                id,
                bankAccountId,
                creditCardBillId,
                externalTransactionId,
                direction,
                bankStatus,
                transactionDate,
                description,
                merchantName,
                amount,
                pluggyCategoryId,
                pluggyCategoryName,
                installmentNumber,
                totalInstallments,
                heuristicHint,
                inboxStatus,
                linkedTransactionId,
                deletedAtProvider,
                createdAt,
                updatedAt
        );
    }

    public void updateFromSync(
            UUID creditCardBillId,
            BankTransactionDirection direction,
            BankTransactionStatus bankStatus,
            LocalDate transactionDate,
            String description,
            String merchantName,
            BigDecimal rawAmount,
            String pluggyCategoryId,
            String pluggyCategoryName,
            Integer installmentNumber,
            Integer totalInstallments,
            boolean isCreditCardAccount,
            boolean syncToInbox,
            Instant now
    ) {
        this.creditCardBillId = creditCardBillId;
        this.direction = Objects.requireNonNull(direction, "direction must not be null");
        this.bankStatus = Objects.requireNonNull(bankStatus, "bankStatus must not be null");
        this.transactionDate = Objects.requireNonNull(transactionDate, "transactionDate must not be null");
        this.description = normalizeRawDescription(description);
        this.merchantName = truncateNullable(merchantName, MAX_MERCHANT_NAME_LENGTH);
        this.amount = normalizePositiveAmount(rawAmount);
        this.pluggyCategoryId = truncateNullable(pluggyCategoryId, 32);
        this.pluggyCategoryName = truncateNullable(pluggyCategoryName, 120);
        this.installmentNumber = installmentNumber;
        this.totalInstallments = totalInstallments;
        reconcileEligibility(isCreditCardAccount, syncToInbox);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void assignBill(UUID creditCardBillId, Instant now) {
        this.creditCardBillId = creditCardBillId;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateHeuristicHint(InboxHeuristicHint hint, Instant now) {
        this.heuristicHint = hint != null ? hint : InboxHeuristicHint.NONE;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void markImported(UUID transactionId, Instant now) {
        Objects.requireNonNull(transactionId, "transactionId must not be null");
        ensureCanBeResolved();
        this.inboxStatus = InboxStatus.IMPORTED;
        this.linkedTransactionId = transactionId;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void markReconciled(UUID transactionId, Instant now) {
        Objects.requireNonNull(transactionId, "transactionId must not be null");
        ensureCanBeResolved();
        this.inboxStatus = InboxStatus.RECONCILED;
        this.linkedTransactionId = transactionId;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void ignore(Instant now) {
        if (this.inboxStatus == InboxStatus.IMPORTED || this.inboxStatus == InboxStatus.RECONCILED) {
            throw new ResourceConflictException("Cannot ignore a bank transaction that is already imported or reconciled.");
        }
        if (this.inboxStatus != InboxStatus.PENDING_REVIEW) {
            throw new BusinessRuleViolationException("Only PENDING_REVIEW bank transactions can be ignored.");
        }
        this.inboxStatus = InboxStatus.IGNORED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void restore(boolean isCreditCardAccount, boolean syncToInbox, Instant now) {
        if (this.inboxStatus != InboxStatus.IGNORED) {
            throw new BusinessRuleViolationException("Only IGNORED bank transactions can be restored.");
        }
        this.inboxStatus = resolveEligibleStatus(isCreditCardAccount, syncToInbox, this.amount, this.deletedAtProvider);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void unlinkTransaction(boolean isCreditCardAccount, boolean syncToInbox, Instant now) {
        this.linkedTransactionId = null;
        if (this.inboxStatus == InboxStatus.IMPORTED || this.inboxStatus == InboxStatus.RECONCILED) {
            this.inboxStatus = resolveEligibleStatus(isCreditCardAccount, syncToInbox, this.amount, this.deletedAtProvider);
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void markDeletedAtProvider(Instant now) {
        this.deletedAtProvider = true;
        if (this.inboxStatus == InboxStatus.PENDING_REVIEW || this.inboxStatus == InboxStatus.IGNORED) {
            this.inboxStatus = InboxStatus.NOT_ELIGIBLE;
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateEligibility(boolean isCreditCardAccount, boolean syncToInbox, Instant now) {
        reconcileEligibility(isCreditCardAccount, syncToInbox);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public String suggestedDescription() {
        String trimmed = description.trim();
        if (trimmed.length() <= MAX_SUGGESTED_DESCRIPTION_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, MAX_SUGGESTED_DESCRIPTION_LENGTH).trim();
    }

    public TransactionType toTransactionType() {
        return direction == BankTransactionDirection.DEBIT ? TransactionType.EXPENSE : TransactionType.INCOME;
    }

    public TransactionStatus targetTransactionStatus() {
        return bankStatus == BankTransactionStatus.POSTED ? TransactionStatus.SETTLED : TransactionStatus.PENDING;
    }

    private void ensureCanBeResolved() {
        if (this.inboxStatus == InboxStatus.IMPORTED || this.inboxStatus == InboxStatus.RECONCILED) {
            throw new ResourceConflictException("Bank transaction has already been imported or reconciled.");
        }
        if (this.amount.signum() <= 0) {
            throw new BusinessRuleViolationException("Bank transactions with amount <= 0 cannot be imported into MonthlyBudget.");
        }
        if (this.deletedAtProvider) {
            throw new BusinessRuleViolationException("Bank transaction was deleted at provider and cannot be imported.");
        }
        if (this.inboxStatus != InboxStatus.PENDING_REVIEW) {
            throw new BusinessRuleViolationException("Only PENDING_REVIEW bank transactions can be imported or reconciled.");
        }
    }

    private void reconcileEligibility(boolean isCreditCardAccount, boolean syncToInbox) {
        if (this.inboxStatus == InboxStatus.PENDING_REVIEW || this.inboxStatus == InboxStatus.NOT_ELIGIBLE) {
            this.inboxStatus = resolveEligibleStatus(isCreditCardAccount, syncToInbox, this.amount, this.deletedAtProvider);
        }
    }

    private static InboxStatus resolveEligibleStatus(
            boolean isCreditCardAccount,
            boolean syncToInbox,
            BigDecimal amount,
            boolean deletedAtProvider
    ) {
        if (isCreditCardAccount || !syncToInbox || deletedAtProvider || amount.signum() <= 0) {
            return InboxStatus.NOT_ELIGIBLE;
        }
        return InboxStatus.PENDING_REVIEW;
    }

    private static String normalizeRawDescription(String value) {
        if (value == null || value.isBlank()) {
            return "Movimentação bancária";
        }
        String trimmed = value.trim();
        return trimmed.length() > MAX_RAW_DESCRIPTION_LENGTH
                ? trimmed.substring(0, MAX_RAW_DESCRIPTION_LENGTH)
                : trimmed;
    }

    private static String truncateNullable(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    private static BigDecimal normalizePositiveAmount(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.abs().setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public UUID getId() {
        return id;
    }

    public UUID getBankAccountId() {
        return bankAccountId;
    }

    public UUID getCreditCardBillId() {
        return creditCardBillId;
    }

    public String getExternalTransactionId() {
        return externalTransactionId;
    }

    public BankTransactionDirection getDirection() {
        return direction;
    }

    public BankTransactionStatus getBankStatus() {
        return bankStatus;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public String getDescription() {
        return description;
    }

    public String getMerchantName() {
        return merchantName;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getPluggyCategoryId() {
        return pluggyCategoryId;
    }

    public String getPluggyCategoryName() {
        return pluggyCategoryName;
    }

    public Integer getInstallmentNumber() {
        return installmentNumber;
    }

    public Integer getTotalInstallments() {
        return totalInstallments;
    }

    public InboxHeuristicHint getHeuristicHint() {
        return heuristicHint;
    }

    public InboxStatus getInboxStatus() {
        return inboxStatus;
    }

    public UUID getLinkedTransactionId() {
        return linkedTransactionId;
    }

    public boolean isDeletedAtProvider() {
        return deletedAtProvider;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
