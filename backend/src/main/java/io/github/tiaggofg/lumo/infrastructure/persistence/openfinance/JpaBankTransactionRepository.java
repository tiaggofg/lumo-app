package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankAccountType;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JpaBankTransactionRepository implements BankTransactionRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaBankTransactionRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public BankTransaction save(BankTransaction transaction) {
        BankTransactionJpaEntity merged = entityManager.merge(BankTransactionJpaEntity.fromDomain(transaction));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public Optional<BankTransaction> findById(UUID id) {
        return Optional.ofNullable(entityManager.find(BankTransactionJpaEntity.class, id))
                .map(BankTransactionJpaEntity::toDomain);
    }

    @Override
    public Optional<BankTransaction> findByBankAccountIdAndExternalTransactionId(UUID bankAccountId, String externalTransactionId) {
        return entityManager.createQuery(
                        "SELECT t FROM BankTransactionJpaEntity t WHERE t.bankAccountId = :accountId AND t.externalTransactionId = :extId",
                        BankTransactionJpaEntity.class
                )
                .setParameter("accountId", bankAccountId)
                .setParameter("extId", externalTransactionId)
                .getResultStream()
                .findFirst()
                .map(BankTransactionJpaEntity::toDomain);
    }

    @Override
    public List<BankTransaction> findByBankAccountId(UUID bankAccountId) {
        return entityManager.createQuery(
                        "SELECT t FROM BankTransactionJpaEntity t WHERE t.bankAccountId = :accountId ORDER BY t.transactionDate DESC, t.createdAt DESC",
                        BankTransactionJpaEntity.class
                )
                .setParameter("accountId", bankAccountId)
                .getResultStream()
                .map(BankTransactionJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<BankTransaction> findByCreditCardBillId(UUID creditCardBillId) {
        return entityManager.createQuery(
                        "SELECT t FROM BankTransactionJpaEntity t WHERE t.creditCardBillId = :billId ORDER BY t.transactionDate DESC, t.createdAt DESC",
                        BankTransactionJpaEntity.class
                )
                .setParameter("billId", creditCardBillId)
                .getResultStream()
                .map(BankTransactionJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<BankTransaction> findByLinkedTransactionId(UUID transactionId) {
        return entityManager.createQuery(
                        "SELECT t FROM BankTransactionJpaEntity t WHERE t.linkedTransactionId = :txId",
                        BankTransactionJpaEntity.class
                )
                .setParameter("txId", transactionId)
                .getResultStream()
                .map(BankTransactionJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<BankTransaction> findBankAccountTransactionsBetween(LocalDate fromDate, LocalDate toDate) {
        return entityManager.createQuery(
                        """
                        SELECT t FROM BankTransactionJpaEntity t
                        JOIN BankAccountJpaEntity a ON a.id = t.bankAccountId
                        WHERE a.accountType = :bankType
                          AND t.transactionDate BETWEEN :fromDate AND :toDate
                          AND t.deletedAtProvider = false
                        """,
                        BankTransactionJpaEntity.class
                )
                .setParameter("bankType", BankAccountType.BANK)
                .setParameter("fromDate", fromDate)
                .setParameter("toDate", toDate)
                .getResultStream()
                .map(BankTransactionJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<BankTransaction> findByConnectionIdAndExternalTransactionIds(UUID pluggyConnectionId, List<String> externalTransactionIds) {
        if (externalTransactionIds == null || externalTransactionIds.isEmpty()) {
            return List.of();
        }
        return entityManager.createQuery(
                        """
                        SELECT t FROM BankTransactionJpaEntity t
                        JOIN BankAccountJpaEntity a ON a.id = t.bankAccountId
                        JOIN BankItemJpaEntity i ON i.id = a.bankItemId
                        WHERE i.pluggyConnectionId = :connId
                          AND t.externalTransactionId IN :extIds
                        """,
                        BankTransactionJpaEntity.class
                )
                .setParameter("connId", pluggyConnectionId)
                .setParameter("extIds", externalTransactionIds)
                .getResultStream()
                .map(BankTransactionJpaEntity::toDomain)
                .toList();
    }
}
