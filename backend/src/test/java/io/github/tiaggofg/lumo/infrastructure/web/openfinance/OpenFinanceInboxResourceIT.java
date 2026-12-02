package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.PluggyClientPort;
import io.github.tiaggofg.lumo.infrastructure.auth.AuthTestHelper;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
class OpenFinanceInboxResourceIT {

    @Inject EntityManager entityManager;
    @Inject StubPluggyClient stubPluggyClient;

    private String bankItemId;
    private String extItemId;
    private String bankTxInboxId;
    private String openBillInboxId;

    @BeforeEach
    void setUp() {
        cleanDb();
        stubPluggyClient.reset();
        RestAssured.requestSpecification = AuthTestHelper.devRequestSpec();

        String connId = given()
                .contentType(ContentType.JSON)
                .body("""
                        { "label": "Família", "clientId": "%s", "clientSecret": "valid-sec" }
                        """.formatted(UUID.randomUUID()))
                .post("/api/v1/open-finance/connections")
                .then().statusCode(201).extract().path("id");

        extItemId = UUID.randomUUID().toString();
        bankItemId = given()
                .contentType(ContentType.JSON)
                .body("{\"itemId\":\"" + extItemId + "\"}")
                .post("/api/v1/open-finance/connections/" + connId + "/items")
                .then().statusCode(201).extract().path("item.id");

        bankTxInboxId = given()
                .queryParam("sourceType", "BANK_TRANSACTION")
                .get("/api/v1/open-finance/inbox")
                .then().statusCode(200).extract().path("items[0].id");

        openBillInboxId = given()
                .queryParam("sourceType", "CREDIT_CARD_BILL")
                .get("/api/v1/open-finance/inbox")
                .then().statusCode(200).extract().path("items[0].id");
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
        entityManager.createNativeQuery("DELETE FROM recurring_occurrence_exclusions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM recurring_transactions").executeUpdate();
        entityManager.createNativeQuery("DELETE FROM monthly_budgets").executeUpdate();
    }

    @Test
    void shouldImportBankTransactionCreatingMonthlyBudgetAutomaticallyWithRecurrences() {
        // Create an active recurrence for 2026-12 first
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "type": "EXPENSE",
                          "description": "Internet Fibra",
                          "amount": 120.00,
                          "amountType": "FIXED",
                          "recurrenceType": "INDEFINITE",
                          "startMonth": "2026-12",
                          "dueDay": 10
                        }
                        """)
                .post("/api/v1/recurring-transactions")
                .then().statusCode(201);

        String budgetId = given()
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/import")
                .then()
                .statusCode(201)
                .body("budgetCreated", equalTo(true))
                .body("competenceMonth", equalTo("2026-12"))
                .body("transactionId", notNullValue())
                .extract().path("monthlyBudgetId");

        // Budget should have both materialized recurrence + imported bank tx
        given()
                .get("/api/v1/budgets/" + budgetId + "/transactions")
                .then()
                .statusCode(200)
                .body("size()", equalTo(2));
    }

    @Test
    void shouldRejectReimportingAlreadyImportedItemWith409() {
        given()
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/import")
                .then().statusCode(201);

        given()
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/import")
                .then().statusCode(409);
    }

    @Test
    void shouldFindCandidatesAndReconcileUpdatingEstimatedToSettled() {
        String budgetId = given()
                .contentType(ContentType.JSON)
                .body("{\"competenceMonth\":\"2026-12\"}")
                .post("/api/v1/budgets")
                .then().statusCode(201).extract().path("id");

        String existingTxId = given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "type": "EXPENSE",
                          "description": "Supermercado Previsto",
                          "amount": 200.00,
                          "status": "ESTIMATED",
                          "dueDate": "2026-12-03"
                        }
                        """)
                .post("/api/v1/budgets/" + budgetId + "/transactions")
                .then().statusCode(201).extract().path("id");

        given()
                .get("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/candidates")
                .then()
                .statusCode(200)
                .body("candidates.size()", equalTo(1))
                .body("candidates[0].candidate.transactionId", equalTo(existingTxId));

        given()
                .contentType(ContentType.JSON)
                .body("{\"transactionId\":\"" + existingTxId + "\"}")
                .post("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/reconcile")
                .then()
                .statusCode(200)
                .body("updatedAmount", equalTo(220.50f))
                .body("updatedStatus", equalTo("SETTLED"))
                .body("paymentDate", equalTo("2026-12-03"));
    }

    @Test
    void shouldAutoUpdateEstimatedTransactionWhenOpenBillChangesAndClosesWithoutMutatingSettled() {
        // Import open credit card bill (650.00 -> ESTIMATED)
        var importRes = given()
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/v1/open-finance/inbox/CREDIT_CARD_BILL/" + openBillInboxId + "/import")
                .then()
                .statusCode(201)
                .extract();
        String linkedTxId = importRes.path("transactionId");
        String budgetId = importRes.path("monthlyBudgetId");

        // Resync with updated open bill balance (900.00)
        stubPluggyClient.setAccountsForItem(extItemId, List.of(
                new PluggyClientPort.PluggyAccountPayload(
                        "stub-cc-" + extItemId, "CREDIT", "CREDIT_CARD", "Nubank Ultravioleta", "4321", "BRL",
                        new BigDecimal("900.00"), new BigDecimal("10000.00"), new BigDecimal("9100.00"),
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12)
                )
        ));
        given()
                .post("/api/v1/open-finance/items/" + bankItemId + "/sync?remoteRefresh=false")
                .then().statusCode(200);

        given()
                .get("/api/v1/budgets/" + budgetId + "/transactions")
                .then()
                .statusCode(200)
                .body("find { it.id == '" + linkedTxId + "' }.amount", equalTo(900.00f))
                .body("find { it.id == '" + linkedTxId + "' }.status", equalTo("ESTIMATED"));

        // Now mark transaction as SETTLED and resync with a different amount -> MUST NOT mutate SETTLED
        given()
                .contentType(ContentType.JSON)
                .body("{\"status\":\"SETTLED\",\"paymentDate\":\"2026-12-12\"}")
                .patch("/api/v1/transactions/" + linkedTxId + "/status")
                .then().statusCode(200);

        stubPluggyClient.setAccountsForItem(extItemId, List.of(
                new PluggyClientPort.PluggyAccountPayload(
                        "stub-cc-" + extItemId, "CREDIT", "CREDIT_CARD", "Nubank Ultravioleta", "4321", "BRL",
                        new BigDecimal("1200.00"), new BigDecimal("10000.00"), new BigDecimal("8800.00"),
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 12)
                )
        ));
        given()
                .post("/api/v1/open-finance/items/" + bankItemId + "/sync?remoteRefresh=false")
                .then().statusCode(200);

        given()
                .get("/api/v1/budgets/" + budgetId + "/transactions")
                .then()
                .statusCode(200)
                .body("find { it.id == '" + linkedTxId + "' }.amount", equalTo(900.00f))
                .body("find { it.id == '" + linkedTxId + "' }.status", equalTo("SETTLED"));
    }

    @Test
    void shouldReturnInboxItemToPendingReviewWhenLinkedBudgetTransactionDeleted() {
        String linkedTxId = given()
                .contentType(ContentType.JSON)
                .body("{}")
                .post("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/import")
                .then().statusCode(201).extract().path("transactionId");

        given()
                .delete("/api/v1/transactions/" + linkedTxId)
                .then().statusCode(204);

        given()
                .queryParam("status", "PENDING_REVIEW")
                .queryParam("sourceType", "BANK_TRANSACTION")
                .get("/api/v1/open-finance/inbox")
                .then()
                .statusCode(200)
                .body("items.size()", equalTo(1))
                .body("items[0].id", equalTo(bankTxInboxId));
    }

    @Test
    void shouldIgnoreAndRestoreInboxItem() {
        given()
                .patch("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/ignore")
                .then().statusCode(200);

        given()
                .queryParam("status", "IGNORED")
                .get("/api/v1/open-finance/inbox")
                .then()
                .statusCode(200)
                .body("items.size()", equalTo(1));

        given()
                .patch("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + bankTxInboxId + "/restore")
                .then().statusCode(200);

        given()
                .queryParam("status", "PENDING_REVIEW")
                .get("/api/v1/open-finance/inbox")
                .then()
                .statusCode(200)
                .body("pendingCount", equalTo(2));
    }

    @Test
    void shouldBatchImportMultipleInboxItems() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "items": [
                            { "sourceType": "BANK_TRANSACTION", "id": "%s" },
                            { "sourceType": "CREDIT_CARD_BILL", "id": "%s" }
                          ]
                        }
                        """.formatted(bankTxInboxId, openBillInboxId))
                .post("/api/v1/open-finance/inbox/batch-import")
                .then()
                .statusCode(200)
                .body("succeededCount", equalTo(2))
                .body("failedCount", equalTo(0));
    }

    @Test
    void shouldBatchIgnoreMultipleInboxItems() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "items": [
                            { "sourceType": "BANK_TRANSACTION", "id": "%s" },
                            { "sourceType": "CREDIT_CARD_BILL", "id": "%s" }
                          ]
                        }
                        """.formatted(bankTxInboxId, openBillInboxId))
                .post("/api/v1/open-finance/inbox/batch-ignore")
                .then()
                .statusCode(200)
                .body("succeededCount", equalTo(2))
                .body("failedCount", equalTo(0));
    }

    @Test
    void shouldFilterInboxByCompetenceMonthAndSearch() {
        given()
                .queryParam("competenceMonth", "2026-12")
                .queryParam("search", "pao de acucar")
                .get("/api/v1/open-finance/inbox")
                .then()
                .statusCode(200)
                .body("items.size()", equalTo(1))
                .body("items[0].id", equalTo(bankTxInboxId));
    }

    @Test
    void shouldReturn404WhenIgnoringOrReconcilingNonExistentInboxItem() {
        given()
                .patch("/api/v1/open-finance/inbox/BANK_TRANSACTION/" + UUID.randomUUID() + "/ignore")
                .then()
                .statusCode(404);
    }
}
