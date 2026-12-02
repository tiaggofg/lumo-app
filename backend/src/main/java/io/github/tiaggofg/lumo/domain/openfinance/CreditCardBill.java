package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.stereotype.AggregateRoot;
import io.github.tiaggofg.lumo.domain.transaction.TransactionStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public final class CreditCardBill implements AggregateRoot<UUID> {

    public static final String OPEN_BILL_PREFIX = "OPEN:";

    private final UUID id;
    private final UUID bankAccountId;
    private String externalBillId;
    private CreditCardBillStatus status;
    private LocalDate dueDate;
    private LocalDate closeDate;
    private BigDecimal totalAmount;
    private InboxStatus inboxStatus;
    private UUID linkedTransactionId;
    private final Instant createdAt;
    private Instant updatedAt;

    private CreditCardBill(
            UUID id,
            UUID bankAccountId,
            String externalBillId,
            CreditCardBillStatus status,
            LocalDate dueDate,
            LocalDate closeDate,
            BigDecimal totalAmount,
            InboxStatus inboxStatus,
            UUID linkedTransactionId,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        if (bankAccountId == null) {
            throw new DomainValidationException("bankAccountId", "Bank account id is required.");
        }
        this.bankAccountId = bankAccountId;
        this.externalBillId = validateExternalBillId(externalBillId);
        this.status = Objects.requireNonNull(status, "status must not be null");
        if (dueDate == null) {
            throw new DomainValidationException("dueDate", "Bill due date is required.");
        }
        this.dueDate = dueDate;
        this.closeDate = closeDate;
        this.totalAmount = normalizeAmount(totalAmount);
        this.inboxStatus = Objects.requireNonNull(inboxStatus, "inboxStatus must not be null");
        this.linkedTransactionId = linkedTransactionId;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static String syntheticOpenExternalId(LocalDate dueDate) {
        Objects.requireNonNull(dueDate, "dueDate must not be null");
        return OPEN_BILL_PREFIX + dueDate;
    }

    public static CreditCardBill create(
            UUID bankAccountId,
            String externalBillId,
            CreditCardBillStatus status,
            LocalDate dueDate,
            LocalDate closeDate,
            BigDecimal totalAmount,
            boolean syncToInbox,
            Instant now
    ) {
        Instant timestamp = Objects.requireNonNull(now, "now must not be null");
        BigDecimal normalized = normalizeAmount(totalAmount);
        InboxStatus initialInboxStatus = resolveEligibleStatus(syncToInbox, normalized);
        return new CreditCardBill(
                UUID.randomUUID(),
                bankAccountId,
                externalBillId,
                status,
                dueDate,
                closeDate,
                normalized,
                initialInboxStatus,
                null,
                timestamp,
                timestamp
        );
    }

    public static CreditCardBill reconstitute(
            UUID id,
            UUID bankAccountId,
            String externalBillId,
            CreditCardBillStatus status,
            LocalDate dueDate,
            LocalDate closeDate,
            BigDecimal totalAmount,
            InboxStatus inboxStatus,
            UUID linkedTransactionId,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new CreditCardBill(
                id,
                bankAccountId,
                externalBillId,
                status,
                dueDate,
                closeDate,
                totalAmount,
                inboxStatus,
                linkedTransactionId,
                createdAt,
                updatedAt
        );
    }

    public void updateFromSync(
            CreditCardBillStatus newStatus,
            LocalDate newDueDate,
            LocalDate newCloseDate,
            BigDecimal newTotalAmount,
            boolean syncToInbox,
            Instant now
    ) {
        this.status = Objects.requireNonNull(newStatus, "status must not be null");
        this.dueDate = Objects.requireNonNull(newDueDate, "dueDate must not be null");
        this.closeDate = newCloseDate;
        this.totalAmount = normalizeAmount(newTotalAmount);
        reconcileEligibility(syncToInbox);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void promoteOpenToClosed(
            String realExternalBillId,
            CreditCardBillStatus newStatus,
            LocalDate newDueDate,
            LocalDate newCloseDate,
            BigDecimal newTotalAmount,
            boolean syncToInbox,
            Instant now
    ) {
        this.externalBillId = validateExternalBillId(realExternalBillId);
        updateFromSync(newStatus, newDueDate, newCloseDate, newTotalAmount, syncToInbox, now);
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
            throw new ResourceConflictException("Cannot ignore a credit card bill that is already imported or reconciled.");
        }
        if (this.inboxStatus != InboxStatus.PENDING_REVIEW) {
            throw new BusinessRuleViolationException("Only PENDING_REVIEW credit card bills can be ignored.");
        }
        this.inboxStatus = InboxStatus.IGNORED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void restore(boolean syncToInbox, Instant now) {
        if (this.inboxStatus != InboxStatus.IGNORED) {
            throw new BusinessRuleViolationException("Only IGNORED credit card bills can be restored.");
        }
        this.inboxStatus = resolveEligibleStatus(syncToInbox, this.totalAmount);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void unlinkTransaction(boolean syncToInbox, Instant now) {
        this.linkedTransactionId = null;
        if (this.inboxStatus == InboxStatus.IMPORTED || this.inboxStatus == InboxStatus.RECONCILED) {
            this.inboxStatus = resolveEligibleStatus(syncToInbox, this.totalAmount);
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateEligibility(boolean syncToInbox, Instant now) {
        reconcileEligibility(syncToInbox);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public boolean isSyntheticOpen() {
        return externalBillId.startsWith(OPEN_BILL_PREFIX);
    }

    public TransactionStatus targetTransactionStatus() {
        return switch (status) {
            case OPEN -> TransactionStatus.ESTIMATED;
            case CLOSED -> TransactionStatus.PENDING;
            case PAID -> TransactionStatus.SETTLED;
        };
    }

    private void ensureCanBeResolved() {
        if (this.inboxStatus == InboxStatus.IMPORTED || this.inboxStatus == InboxStatus.RECONCILED) {
            throw new ResourceConflictException("Credit card bill has already been imported or reconciled.");
        }
        if (this.totalAmount.signum() <= 0) {
            throw new BusinessRuleViolationException("Credit card bills with total amount <= 0 cannot be imported into MonthlyBudget.");
        }
        if (this.inboxStatus != InboxStatus.PENDING_REVIEW) {
            throw new BusinessRuleViolationException("Only PENDING_REVIEW credit card bills can be imported or reconciled.");
        }
    }

    private void reconcileEligibility(boolean syncToInbox) {
        if (this.inboxStatus == InboxStatus.PENDING_REVIEW || this.inboxStatus == InboxStatus.NOT_ELIGIBLE) {
            this.inboxStatus = resolveEligibleStatus(syncToInbox, this.totalAmount);
        }
    }

    private static InboxStatus resolveEligibleStatus(boolean syncToInbox, BigDecimal amount) {
        return (syncToInbox && amount.signum() > 0) ? InboxStatus.PENDING_REVIEW : InboxStatus.NOT_ELIGIBLE;
    }

    private static String validateExternalBillId(String value) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException("externalBillId", "External bill id is required.");
        }
        return value.trim();
    }

    private static BigDecimal normalizeAmount(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public UUID getId() {
        return id;
    }

    public UUID getBankAccountId() {
        return bankAccountId;
    }

    public String getExternalBillId() {
        return externalBillId;
    }

    public CreditCardBillStatus getStatus() {
        return status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public LocalDate getCloseDate() {
        return closeDate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public InboxStatus getInboxStatus() {
        return inboxStatus;
    }

    public UUID getLinkedTransactionId() {
        return linkedTransactionId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
