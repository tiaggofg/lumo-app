package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillStatus;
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
@Table(name = "credit_card_bills")
public class CreditCardBillJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "bank_account_id", nullable = false)
    private UUID bankAccountId;

    @Column(name = "external_bill_id", nullable = false, length = 64)
    private String externalBillId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private CreditCardBillStatus status;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "close_date")
    private LocalDate closeDate;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "inbox_status", nullable = false, length = 24)
    private InboxStatus inboxStatus;

    @Column(name = "linked_transaction_id")
    private UUID linkedTransactionId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CreditCardBillJpaEntity() {
    }

    public static CreditCardBillJpaEntity fromDomain(CreditCardBill domain) {
        CreditCardBillJpaEntity e = new CreditCardBillJpaEntity();
        e.id = domain.getId();
        e.bankAccountId = domain.getBankAccountId();
        e.externalBillId = domain.getExternalBillId();
        e.status = domain.getStatus();
        e.dueDate = domain.getDueDate();
        e.closeDate = domain.getCloseDate();
        e.totalAmount = domain.getTotalAmount();
        e.inboxStatus = domain.getInboxStatus();
        e.linkedTransactionId = domain.getLinkedTransactionId();
        e.createdAt = domain.getCreatedAt();
        e.updatedAt = domain.getUpdatedAt();
        return e;
    }

    public CreditCardBill toDomain() {
        return CreditCardBill.reconstitute(
                id, bankAccountId, externalBillId, status, dueDate, closeDate,
                totalAmount, inboxStatus, linkedTransactionId, createdAt, updatedAt
        );
    }

    public UUID getId() {
        return id;
    }
}
