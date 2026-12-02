package io.github.tiaggofg.lumo.infrastructure.persistence.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankAccount;
import io.github.tiaggofg.lumo.domain.openfinance.BankAccountRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JpaBankAccountRepository implements BankAccountRepository {

    private final EntityManager entityManager;

    @Inject
    public JpaBankAccountRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public BankAccount save(BankAccount account) {
        BankAccountJpaEntity merged = entityManager.merge(BankAccountJpaEntity.fromDomain(account));
        entityManager.flush();
        return merged.toDomain();
    }

    @Override
    public Optional<BankAccount> findById(UUID id) {
        return Optional.ofNullable(entityManager.find(BankAccountJpaEntity.class, id))
                .map(BankAccountJpaEntity::toDomain);
    }

    @Override
    public List<BankAccount> findByBankItemId(UUID bankItemId) {
        return entityManager.createQuery(
                        "SELECT a FROM BankAccountJpaEntity a WHERE a.bankItemId = :itemId ORDER BY a.name ASC",
                        BankAccountJpaEntity.class
                )
                .setParameter("itemId", bankItemId)
                .getResultStream()
                .map(BankAccountJpaEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<BankAccount> findByBankItemIdAndExternalAccountId(UUID bankItemId, String externalAccountId) {
        return entityManager.createQuery(
                        "SELECT a FROM BankAccountJpaEntity a WHERE a.bankItemId = :itemId AND a.externalAccountId = :extId",
                        BankAccountJpaEntity.class
                )
                .setParameter("itemId", bankItemId)
                .setParameter("extId", externalAccountId)
                .getResultStream()
                .findFirst()
                .map(BankAccountJpaEntity::toDomain);
    }

    @Override
    public List<BankAccount> findAll() {
        return entityManager.createQuery(
                        "SELECT a FROM BankAccountJpaEntity a ORDER BY a.name ASC",
                        BankAccountJpaEntity.class
                )
                .getResultStream()
                .map(BankAccountJpaEntity::toDomain)
                .toList();
    }
}
