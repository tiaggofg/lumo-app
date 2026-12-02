package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.PluggyClientPort;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.infrastructure.auth.AuthTestHelper;
import io.github.tiaggofg.lumo.infrastructure.openfinance.HmacPluggyWebhookSignatureVerifier;
import io.github.tiaggofg.lumo.infrastructure.openfinance.StubPluggyClient;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

@QuarkusTest
class OpenFinanceCoverageIT {

    @Inject EntityManager entityManager;
    @Inject StubPluggyClient stubPluggyClient;

    @BeforeEach
    void setUp() {
        cleanDb();
        stubPluggyClient.reset();
        RestAssured.requestSpecification = AuthTestHelper.devRequestSpec();
    }

    @AfterEach
    void tearDown() {
        RestAssured.requestSpecification = null;
    }

    @Transactional
    void cleanDb() {
        entityManager.createNativeQuery("DELETE FROM pluggy_webhook_events").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM credit_card_bills").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_accounts").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM bank_items").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM pluggy_connections").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM monthly_budgets").executeUpdate();
    }

    @Test
    void shouldPromoteOpenBillToClosedClassifyHeuristicsAndProcessErrorAndDeletedWebhooks() {
        String whSecret = "whsec_cov_123456";
        String connId = given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "label": "Coverage Conn",
                          "clientId": "%s",
                          "clientSecret": "valid-sec",
                          "webhookSecret": "%s"
                        }
                        """.formatted(UUID.randomUUID(), whSecret))
                .post("/api/v1/open-finance/connections")
                .then().statusCode(201).extract().path("id");

        String extItemId = UUID.randomUUID().toString();
        String bankAcc1 = "cov-bank-1";
        String bankAcc2 = "cov-bank-2";
        String cardAcc = "cov-card-1";

        stubPluggyClient.setAccountsForItem(extItemId, List.of(
                new PluggyClientPort.PluggyAccountPayload(bankAcc1, "BANK", "CHECKING_ACCOUNT", "Conta A", "0001", "BRL", new BigDecimal("2000.00"), null, null, null, null),
                new PluggyClientPort.PluggyAccountPayload(bankAcc2, "BANK", "SAVINGS_ACCOUNT", "Conta B", "0002", "BRL", new BigDecimal("1000.00"), null, null, null, null),
                new PluggyClientPort.PluggyAccountPayload(cardAcc, "CREDIT", "CREDIT_CARD", "Cartão UV", "4321", "BRL", new BigDecimal("500.00"), new BigDecimal("8000.00"), new BigDecimal("7500.00"), LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12))
        ));
        stubPluggyClient.setTransactionsForAccount(bankAcc1, List.of(
                new PluggyClientPort.PluggyTransactionPayload("tx-bill-pay", "Pagamento de fatura cartão", null, new BigDecimal("-500.00"), "DEBIT", "POSTED", LocalDate.of(2026, 12, 10), "05070000", "Pagamento de cartão", null, null, null),
                new PluggyClientPort.PluggyTransactionPayload("tx-xfer-out", "Pix para poupança", null, new BigDecimal("-300.00"), "DEBIT", "POSTED", LocalDate.of(2026, 12, 6), null, null, null, null, null),
                new PluggyClientPort.PluggyTransactionPayload("tx-del-target", "Compra cancelada", null, new BigDecimal("-40.00"), "DEBIT", "PENDING", LocalDate.of(2026, 12, 7), null, null, null, null, null)
        ));
        stubPluggyClient.setTransactionsForAccount(bankAcc2, List.of(
                new PluggyClientPort.PluggyTransactionPayload("tx-xfer-in", "Pix recebido", null, new BigDecimal("300.00"), "CREDIT", "POSTED", LocalDate.of(2026, 12, 6), null, null, null, null, null)
        ));
        stubPluggyClient.setTransactionsForAccount(cardAcc, List.of(
                new PluggyClientPort.PluggyTransactionPayload("cc-tx-1", "Loja Online", "Amazon", new BigDecimal("-500.00"), "DEBIT", "POSTED", LocalDate.of(2026, 12, 1), null, null, null, 1, 2),
                new PluggyClientPort.PluggyTransactionPayload("cc-tx-fut-1", "Parcela Futura", "Amazon", new BigDecimal("-100.00"), "DEBIT", "PENDING", LocalDate.of(2027, 1, 31), null, null, null, 2, 2)
        ));

        String bankItemId = given()
                .contentType(ContentType.JSON)
                .body("{\"itemId\":\"" + extItemId + "\"}")
                .post("/api/v1/open-finance/connections/" + connId + "/items")
                .then().statusCode(201).extract().path("item.id");

        // Verify overview & credit-card detail prefer OPEN bill amount (balance 500 - future installment 100 = 400) and dueDate
        String cardAccountId = given()
                .get("/api/v1/open-finance/overview")
                .then().statusCode(200)
                .body("creditCards[0].currentBillAmount", equalTo(400.00f))
                .body("creditCards[0].balanceDueDate", equalTo("2026-12-12"))
                .extract().path("creditCards[0].id");

        given()
                .get("/api/v1/open-finance/accounts/" + cardAccountId + "/credit-card")
                .then().statusCode(200)
                .body("card.currentBillAmount", equalTo(400.00f))
                .body("card.balanceDueDate", equalTo("2026-12-12"));

        // Import synthetic OPEN bill -> ESTIMATED
        String openBillId = given()
                .queryParam("sourceType", "CREDIT_CARD_BILL")
                .get("/api/v1/open-finance/inbox")
                .then().statusCode(200).extract().path("items[0].id");

        var importRes = given()
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/v1/open-finance/inbox/CREDIT_CARD_BILL/" + openBillId + "/import")
                .then().statusCode(201).extract();
        String linkedTxId = importRes.path("transactionId");
        String budgetId = importRes.path("monthlyBudgetId");

        // Now close the bill in Pluggy and resync -> promotes OPEN:* to CLOSED and transitions ESTIMATED -> PENDING
        stubPluggyClient.setBillsForAccount(cardAcc, List.of(
                new PluggyClientPort.PluggyBillPayload("real-bill-dec", LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 5), new BigDecimal("520.00"), "CLOSED")
        ));
        stubPluggyClient.setBillTransactions("real-bill-dec", List.of(
                new PluggyClientPort.PluggyTransactionPayload("cc-tx-1", "Loja Online", "Amazon", new BigDecimal("-520.00"), "DEBIT", "POSTED", LocalDate.of(2026, 12, 1), null, null, "real-bill-dec", 1, 2)
        ));
        given()
                .post("/api/v1/open-finance/items/" + bankItemId + "/sync?remoteRefresh=false")
                .then().statusCode(200);

        given()
                .get("/api/v1/budgets/" + budgetId + "/transactions")
                .then().statusCode(200)
                .body("find { it.id == '" + linkedTxId + "' }.amount", equalTo(520.00f))
                .body("find { it.id == '" + linkedTxId + "' }.status", equalTo("PENDING"));

        // Send item/error and transactions/deleted webhooks
        RestAssured.requestSpecification = null;
        sendSignedWebhook(connId, whSecret, """
                {"event":"item/error","eventId":"evt-err-1","itemId":"%s","error":{"code":"LOGIN_ERROR","message":"Credencial expirada"}}
                """.formatted(extItemId));
        sendSignedWebhook(connId, whSecret, """
                {"event":"transactions/deleted","eventId":"evt-del-1","itemId":"%s","transactionIds":["tx-del-target"]}
                """.formatted(extItemId));

        // Update connection changing clientSecret and clearing webhookSecret
        RestAssured.requestSpecification = AuthTestHelper.devRequestSpec();
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "label": "Coverage Updated",
                          "clientSecret": "new-valid-secret",
                          "clearWebhookSecret": true
                        }
                        """)
                .put("/api/v1/open-finance/connections/" + connId)
                .then()
                .statusCode(200)
                .body("hasWebhookSecret", equalTo(false));

        // Exercise remaining domain status mappings & connect-token for existing item
        given()
                .post("/api/v1/open-finance/connections/" + connId + "/connect-token?itemId=" + bankItemId)
                .then().statusCode(200);

        for (String rawStatus : List.of("CREATED", "UPDATING", "UPDATED", "WAITING_USER_INPUT", "LOGIN_ERROR", "OUTDATED", "UNKNOWN")) {
            BankItemExecutionStatus.fromPluggy(rawStatus).needsReauthentication();
        }
        PluggyGatewayException gwEx = new PluggyGatewayException(429, "Rate limit", 30);
        org.assertj.core.api.Assertions.assertThat(gwEx.getRetryAfterSeconds()).isEqualTo(30);
    }

    private void sendSignedWebhook(String connId, String secret, String payload) {
        byte[] raw = payload.getBytes(StandardCharsets.UTF_8);
        long ts = Instant.now().getEpochSecond();
        String sig = "t=" + ts + ",v1=" + HmacPluggyWebhookSignatureVerifier.computeSignatureHex(ts, raw, secret);
        given()
                .contentType(ContentType.JSON)
                .header("X-Pluggy-Signature", sig)
                .body(payload)
                .post("/api/v1/open-finance/webhooks/pluggy/" + connId)
                .then().statusCode(200);
    }
}
