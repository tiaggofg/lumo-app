package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionDirection;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxHeuristicHint;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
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
@Table(name = "bank_transactions")
public class BankTransactionJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "bank_account_id", nullable = false)
    private UUID bankAccountId;

    @Column(name = "credit_card_bill_id")
    private UUID creditCardBillId;

    @Column(name = "external_transaction_id", nullable = false, length = 64)
    private String externalTransactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 16)
    private BankTransactionDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(name = "bank_status", nullable = false, length = 16)
    private BankTransactionStatus bankStatus;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(name = "description", nullable = false, length = 500)
    private String description;

    @Column(name = "merchant_name", length = 200)
    private String merchantName;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "pluggy_category_id", length = 32)
    private String pluggyCategoryId;

    @Column(name = "pluggy_category_name", length = 120)
    private String pluggyCategoryName;

    @Column(name = "installment_number")
    private Integer installmentNumber;

    @Column(name = "total_installments")
    private Integer totalInstallments;

    @Enumerated(EnumType.STRING)
    @Column(name = "heuristic_hint", nullable = false, length = 40)
    private InboxHeuristicHint heuristicHint;

    @Enumerated(EnumType.STRING)
    @Column(name = "inbox_status", nullable = false, length = 24)
    private InboxStatus inboxStatus;

    @Column(name = "linked_transaction_id")
    private UUID linkedTransactionId;

    @Column(name = "deleted_at_provider", nullable = false)
    private boolean deletedAtProvider;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BankTransactionJpaEntity() {
    }

    public static BankTransactionJpaEntity fromDomain(BankTransaction domain) {
        BankTransactionJpaEntity e = new BankTransactionJpaEntity();
        e.id = domain.getId();
        e.bankAccountId = domain.getBankAccountId();
        e.creditCardBillId = domain.getCreditCardBillId();
        e.externalTransactionId = domain.getExternalTransactionId();
        e.direction = domain.getDirection();
        e.bankStatus = domain.getBankStatus();
        e.transactionDate = domain.getTransactionDate();
        e.description = domain.getDescription();
        e.merchantName = domain.getMerchantName();
        e.amount = domain.getAmount();
        e.pluggyCategoryId = domain.getPluggyCategoryId();
        e.pluggyCategoryName = domain.getPluggyCategoryName();
        e.installmentNumber = domain.getInstallmentNumber();
        e.totalInstallments = domain.getTotalInstallments();
        e.heuristicHint = domain.getHeuristicHint();
        e.inboxStatus = domain.getInboxStatus();
        e.linkedTransactionId = domain.getLinkedTransactionId();
        e.deletedAtProvider = domain.isDeletedAtProvider();
        e.createdAt = domain.getCreatedAt();
        e.updatedAt = domain.getUpdatedAt();
        return e;
    }

    public BankTransaction toDomain() {
        return BankTransaction.reconstitute(
                id, bankAccountId, creditCardBillId, externalTransactionId,
                direction, bankStatus, transactionDate, description, merchantName,
                amount, pluggyCategoryId, pluggyCategoryName,
                installmentNumber, totalInstallments, heuristicHint,
                inboxStatus, linkedTransactionId, deletedAtProvider,
                createdAt, updatedAt
        );
    }

    public UUID getId() {
        return id;
    }
}
