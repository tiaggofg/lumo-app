package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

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

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
class BankAccountAndCategoryIT {

    @Inject EntityManager entityManager;
    @Inject StubPluggyClient stubPluggyClient;

    private String bankAccountId;
    private String creditCardId;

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

        given()
                .contentType(ContentType.JSON)
                .body("{\"itemId\":\"" + UUID.randomUUID() + "\"}")
                .post("/api/v1/open-finance/connections/" + connId + "/items")
                .then().statusCode(201);

        var overview = given().get("/api/v1/open-finance/overview").then().statusCode(200).extract();
        bankAccountId = overview.path("bankAccounts[0].id");
        creditCardId = overview.path("creditCards[0].id");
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
    }

    @Test
    void shouldReturnOverviewWithConsolidatedBalanceAndPendingCount() {
        given()
                .get("/api/v1/open-finance/overview")
                .then()
                .statusCode(200)
                .body("hasConnections", equalTo(true))
                .body("totalBankBalance", equalTo(1500.00f))
                .body("pendingInboxCount", equalTo(2))
                .body("bankAccounts.size()", equalTo(1))
                .body("creditCards.size()", equalTo(1));
    }

    @Test
    void shouldUpdateBankAccountNicknameBeneficiaryAndSyncToInbox() {
        String familiaId = "20000000-0000-0000-0000-000000000001";
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customName": "Conta Principal",
                          "defaultBeneficiaryId": "%s",
                          "syncToInbox": false
                        }
                        """.formatted(familiaId))
                .patch("/api/v1/open-finance/accounts/" + bankAccountId)
                .then()
                .statusCode(200)
                .body("displayName", equalTo("Conta Principal"))
                .body("syncToInbox", equalTo(false));

        // Bank tx became NOT_ELIGIBLE, leaving only 1 pending bill
        given()
                .get("/api/v1/open-finance/overview")
                .then()
                .statusCode(200)
                .body("pendingInboxCount", equalTo(1));
    }

    @Test
    void shouldReturnCreditCardDetailWithOpenBillAndAccentInsensitivePurchaseSearch() {
        given()
                .queryParam("search", "farmacia")
                .get("/api/v1/open-finance/accounts/" + creditCardId + "/credit-card")
                .then()
                .statusCode(200)
                .body("bills.size()", equalTo(1))
                .body("selectedBill.status", equalTo("OPEN"))
                .body("purchases.size()", equalTo(1))
                .body("purchases[0].description", equalTo("Farmácia São Paulo"))
                .body("purchases[0].installmentNumber", equalTo(1))
                .body("purchases[0].totalInstallments", equalTo(3))
                .body("filteredPurchasesTotal", equalTo(650.00f));
    }

    @Test
    void shouldRejectCreditCardDetailForNonCardAccountWith422() {
        given()
                .get("/api/v1/open-finance/accounts/" + bankAccountId + "/credit-card")
                .then()
                .statusCode(422);
    }

    @Test
    void shouldListAndSearchPluggyCategoryMappings() {
        given()
                .queryParam("search", "supermercados")
                .get("/api/v1/open-finance/category-mappings")
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(1))
                .body("[0].lumoCategoryName", equalTo("Alimentação"));
    }

    @Test
    void shouldSyncPluggyCategoriesFromProvider() {
        given()
                .post("/api/v1/open-finance/categories/sync")
                .then()
                .statusCode(200)
                .body("syncedCount", equalTo(2));
    }

    @Test
    void shouldUpsertAndDeleteCategoryMappingAndReflectInInbox() {
        String lazerCatId = "10000000-0000-0000-0000-000000000008";
        given()
                .contentType(ContentType.JSON)
                .body("{\"lumoCategoryId\":\"" + lazerCatId + "\"}")
                .put("/api/v1/open-finance/category-mappings/10010000")
                .then()
                .statusCode(200)
                .body("lumoCategoryId", equalTo(lazerCatId));

        given()
                .queryParam("sourceType", "BANK_TRANSACTION")
                .get("/api/v1/open-finance/inbox")
                .then()
                .statusCode(200)
                .body("items[0].suggestedCategoryId", equalTo(lazerCatId))
                .body("items[0].suggestedCategoryName", equalTo("Lazer"));

        given()
                .delete("/api/v1/open-finance/category-mappings/10010000")
                .then()
                .statusCode(204);
    }

    @Test
    void shouldReturn404ForMissingAccountOrCategoryMapping() {
        given()
                .get("/api/v1/open-finance/accounts/" + UUID.randomUUID() + "/credit-card")
                .then()
                .statusCode(404);
        given()
                .delete("/api/v1/open-finance/category-mappings/non-existent-id")
                .then()
                .statusCode(404);
    }
}
