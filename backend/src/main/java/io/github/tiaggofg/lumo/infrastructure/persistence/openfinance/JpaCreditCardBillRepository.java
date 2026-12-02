package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBill;
import io.github.tiaggofg.lumo.domain.openfinance.CreditCardBillRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JpaCreditCardBillRepository implements CreditCardBillRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaCreditCardBillRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public CreditCardBill save(CreditCardBill bill) {
        CreditCardBillJpaEntity merged = entityManager.merge(CreditCardBillJpaEntity.fromDomain(bill));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public Optional<CreditCardBill> findById(UUID id) {
        return Optional.ofNullable(entityManager.find(CreditCardBillJpaEntity.class, id))
                .map(CreditCardBillJpaEntity::toDomain);
    }

    @Override
    public List<CreditCardBill> findByBankAccountId(UUID bankAccountId) {
        return entityManager.createQuery(
                        "SELECT b FROM CreditCardBillJpaEntity b WHERE b.bankAccountId = :accountId ORDER BY b.dueDate DESC",
                        CreditCardBillJpaEntity.class
                )
                .setParameter("accountId", bankAccountId)
                .getResultStream()
                .map(CreditCardBillJpaEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<CreditCardBill> findByBankAccountIdAndExternalBillId(UUID bankAccountId, String externalBillId) {
        return entityManager.createQuery(
                        "SELECT b FROM CreditCardBillJpaEntity b WHERE b.bankAccountId = :accountId AND b.externalBillId = :extId",
                        CreditCardBillJpaEntity.class
                )
                .setParameter("accountId", bankAccountId)
                .setParameter("extId", externalBillId)
                .getResultStream()
                .findFirst()
                .map(CreditCardBillJpaEntity::toDomain);
    }

    @Override
    public List<CreditCardBill> findSyntheticOpenBillsByBankAccountId(UUID bankAccountId) {
        return entityManager.createQuery(
                        "SELECT b FROM CreditCardBillJpaEntity b WHERE b.bankAccountId = :accountId AND b.externalBillId LIKE :prefix ORDER BY b.dueDate DESC",
                        CreditCardBillJpaEntity.class
                )
                .setParameter("accountId", bankAccountId)
                .setParameter("prefix", CreditCardBill.OPEN_BILL_PREFIX + "%")
                .getResultStream()
                .map(CreditCardBillJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<CreditCardBill> findByLinkedTransactionId(UUID transactionId) {
        return entityManager.createQuery(
                        "SELECT b FROM CreditCardBillJpaEntity b WHERE b.linkedTransactionId = :txId",
                        CreditCardBillJpaEntity.class
                )
                .setParameter("txId", transactionId)
                .getResultStream()
                .map(CreditCardBillJpaEntity::toDomain)
                .toList();
    }

    @Override
    public List<CreditCardBill> findAll() {
        return entityManager.createQuery(
                        "SELECT b FROM CreditCardBillJpaEntity b ORDER BY b.dueDate DESC",
                        CreditCardBillJpaEntity.class
                )
                .getResultStream()
                .map(CreditCardBillJpaEntity::toDomain)
                .toList();
    }
}
