package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.PluggyClientPort;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.quarkus.test.Mock;
import jakarta.enterprise.context.ApplicationScoped;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Mock
@ApplicationScoped
public class StubPluggyClient implements PluggyClientPort {

    private final AtomicBoolean rejectAuth = new AtomicBoolean(false);
    private final Map<String, List<PluggyAccountPayload>> accountsByItem = new ConcurrentHashMap<>();
    private final Map<String, List<PluggyTransactionPayload>> txsByAccount = new ConcurrentHashMap<>();
    private final Map<String, List<PluggyBillPayload>> billsByAccount = new ConcurrentHashMap<>();
    private final Map<String, List<PluggyTransactionPayload>> billTxsByBill = new ConcurrentHashMap<>();
    private volatile List<PluggyCategoryPayload> categories = List.of(
            new PluggyCategoryPayload("10010000", "Groceries", "Supermercados", "10000000"),
            new PluggyCategoryPayload("11010000", "Ride-hailing", "Transporte por App", "11000000")
    );

    public void reset() {
        rejectAuth.set(false);
        accountsByItem.clear();
        txsByAccount.clear();
        billsByAccount.clear();
        billTxsByBill.clear();
    }

    public void setRejectAuth(boolean reject) {
        rejectAuth.set(reject);
    }

    public void setAccountsForItem(String externalItemId, List<PluggyAccountPayload> accounts) {
        accountsByItem.put(externalItemId, accounts);
    }

    public void setTransactionsForAccount(String externalAccountId, List<PluggyTransactionPayload> txs) {
        txsByAccount.put(externalAccountId, txs);
    }

    public void setBillsForAccount(String externalAccountId, List<PluggyBillPayload> bills) {
        billsByAccount.put(externalAccountId, bills);
    }

    public void setBillTransactions(String externalBillId, List<PluggyTransactionPayload> txs) {
        billTxsByBill.put(externalBillId, txs);
    }

    @Override
    public String authenticate(UUID clientId, String clientSecret) {
        if (rejectAuth.get() || "invalid-secret".equals(clientSecret)) {
            throw new BusinessRuleViolationException("Credenciais Pluggy inválidas (stub).");
        }
        return "stub-api-key-" + clientId;
    }

    @Override
    public String createConnectToken(String apiKey, String externalItemIdOrNull) {
        return "stub-connect-token-" + (externalItemIdOrNull != null ? externalItemIdOrNull : "new");
    }

    @Override
    public PluggyItemPayload getItem(String apiKey, String externalItemId) {
        return new PluggyItemPayload(externalItemId, 201, "Nubank", "UPDATED", "SUCCESS", null);
    }

    @Override
    public PluggyItemPayload triggerItemRefresh(String apiKey, String externalItemId) {
        return new PluggyItemPayload(externalItemId, 201, "Nubank", "UPDATING", "SUCCESS", null);
    }

    @Override
    public List<PluggyAccountPayload> listAccounts(String apiKey, String externalItemId) {
        return accountsByItem.getOrDefault(externalItemId, List.of(
                new PluggyAccountPayload(
                        "stub-bank-" + externalItemId,
                        "BANK",
                        "CHECKING_ACCOUNT",
                        "Conta Corrente Nubank",
                        "0001",
                        "BRL",
                        new BigDecimal("1500.00"),
                        null,
                        null,
                        null,
                        null
                ),
                new PluggyAccountPayload(
                        "stub-cc-" + externalItemId,
                        "CREDIT",
                        "CREDIT_CARD",
                        "Nubank Ultravioleta",
                        "4321",
                        "BRL",
                        new BigDecimal("650.00"),
                        new BigDecimal("10000.00"),
                        new BigDecimal("9350.00"),
                        LocalDate.of(2026, 12, 5),
                        LocalDate.of(2026, 12, 12)
                )
        ));
    }

    @Override
    public PluggyTransactionsPage listTransactionsV2(String apiKey, String externalAccountId, LocalDate dateFrom, String afterCursor) {
        if (afterCursor != null) {
            return new PluggyTransactionsPage(List.of(), null);
        }
        List<PluggyTransactionPayload> configured = txsByAccount.get(externalAccountId);
        if (configured != null) {
            return new PluggyTransactionsPage(configured, null);
        }
        if (externalAccountId.startsWith("stub-cc-")) {
            return new PluggyTransactionsPage(List.of(
                    new PluggyTransactionPayload(
                            "cc-open-tx-1",
                            "Farmácia São Paulo",
                            "Drogasil",
                            new BigDecimal("-650.00"),
                            "DEBIT",
                            "POSTED",
                            LocalDate.of(2026, 12, 2),
                            "12010000",
                            "Farmácia",
                            null,
                            1,
                            3
                    )
            ), null);
        }
        return new PluggyTransactionsPage(List.of(
                new PluggyTransactionPayload(
                        "bank-tx-1",
                        "Supermercado Pão de Açúcar",
                        "GPA",
                        new BigDecimal("-220.50"),
                        "DEBIT",
                        "POSTED",
                        LocalDate.of(2026, 12, 3),
                        "10010000",
                        "Supermercados",
                        null,
                        null,
                        null
                )
        ), null);
    }

    @Override
    public List<PluggyBillPayload> listBills(String apiKey, String externalAccountId) {
        return billsByAccount.getOrDefault(externalAccountId, List.of());
    }

    @Override
    public List<PluggyTransactionPayload> listBillTransactions(String apiKey, String externalBillId) {
        return billTxsByBill.getOrDefault(externalBillId, List.of());
    }

    @Override
    public List<PluggyCategoryPayload> listCategories(String apiKey) {
        return categories;
    }
}
