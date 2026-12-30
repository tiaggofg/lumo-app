package io.github.tiaggofg.lumo.infrastructure.web.shopping;

import io.github.tiaggofg.lumo.infrastructure.auth.AuthTestHelper;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
class ShoppingListBatchActionsIT {

    @Inject
    EntityManager entityManager;

    @BeforeEach
    @Transactional
    void cleanDb() {
        entityManager.createNativeQuery("DELETE FROM shopping_lists").executeUpdate();
        RestAssured.requestSpecification = AuthTestHelper.devRequestSpec();
    }

    @AfterEach
    void clearAuth() {
        RestAssured.requestSpecification = null;
    }

    @Test
    void shouldDuplicateCompletedListWithAndWithoutPrices() {
        String sourceId = createList("Mercado Mensal", "Lista base");
        String coffeeId = addItem(sourceId, """
                {"name": "Café", "quantity": 2, "unit": "PCT", "section": "Mercearia", "unitPrice": 18.50, "notes": "Extra forte"}
                """);
        addItem(sourceId, """
                {"name": "Ralo", "quantity": 1, "unit": "UN", "section": "Banheiro", "unitPrice": 12.00}
                """);
        setPurchased(sourceId, coffeeId, true);
        given().patch("/api/v1/shopping-lists/" + sourceId + "/complete").then().statusCode(200);

        // Duplicate keeping prices -> 201
        String copyWithPricesId = given()
                .contentType(ContentType.JSON)
                .body("""
                        {"title": "Mercado Mensal (cópia)", "keepPrices": true}
                        """)
                .post("/api/v1/shopping-lists/" + sourceId + "/duplicate")
                .then()
                .statusCode(201)
                .body("title", equalTo("Mercado Mensal (cópia)"))
                .body("notes", equalTo("Lista base"))
                .body("status", equalTo("ACTIVE"))
                .body("completedAt", nullValue())
                .body("totalItemsCount", equalTo(2))
                .body("purchasedItemsCount", equalTo(0))
                .body("pricedItemsCount", equalTo(2))
                .body("cartTotal", equalTo(0.0f))
                .body("estimatedTotal", equalTo(49.0f))
                .extract().path("id");

        given()
                .get("/api/v1/shopping-lists/" + copyWithPricesId)
                .then()
                .statusCode(200)
                .body("items.name", contains("Café", "Ralo"))
                .body("items.section", contains("Mercearia", "Banheiro"))
                .body("items.purchased", contains(false, false))
                .body("items[0].unitPrice", equalTo(18.5f))
                .body("items[0].subtotal", equalTo(37.0f))
                .body("items[0].notes", equalTo("Extra forte"));

        // Duplicate without prices -> 201
        String copyWithoutPricesId = given()
                .contentType(ContentType.JSON)
                .body("""
                        {"title": "Mercado Sem Preços", "keepPrices": false}
                        """)
                .post("/api/v1/shopping-lists/" + sourceId + "/duplicate")
                .then()
                .statusCode(201)
                .body("status", equalTo("ACTIVE"))
                .body("totalItemsCount", equalTo(2))
                .body("purchasedItemsCount", equalTo(0))
                .body("pricedItemsCount", equalTo(0))
                .body("cartTotal", equalTo(0.0f))
                .body("estimatedTotal", equalTo(0.0f))
                .extract().path("id");

        given()
                .get("/api/v1/shopping-lists/" + copyWithoutPricesId)
                .then()
                .statusCode(200)
                .body("items[0].unitPrice", nullValue())
                .body("items[0].subtotal", nullValue())
                .body("items[0].section", equalTo("Mercearia"))
                .body("items[0].purchased", equalTo(false));
    }

    @Test
    void shouldDuplicateActiveAndEmptyListsAndValidateInput() {
        String activeId = createList("Ativa", null);
        addItem(activeId, "{\"name\": \"Leite\", \"unitPrice\": 6.00}");

        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"Ativa (cópia)\", \"keepPrices\": true}")
                .post("/api/v1/shopping-lists/" + activeId + "/duplicate")
                .then()
                .statusCode(201)
                .body("status", equalTo("ACTIVE"))
                .body("totalItemsCount", equalTo(1))
                .body("estimatedTotal", equalTo(6.0f));

        String emptyId = createList("Vazia", null);
        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"Vazia (cópia)\", \"keepPrices\": true}")
                .post("/api/v1/shopping-lists/" + emptyId + "/duplicate")
                .then()
                .statusCode(201)
                .body("status", equalTo("ACTIVE"))
                .body("totalItemsCount", equalTo(0))
                .body("estimatedTotal", equalTo(0.0f));

        // Blank title -> 400
        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"   \", \"keepPrices\": true}")
                .post("/api/v1/shopping-lists/" + activeId + "/duplicate")
                .then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("errors[0].field", equalTo("title"));

        // Missing keepPrices -> 400
        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"Sem flag\"}")
                .post("/api/v1/shopping-lists/" + activeId + "/duplicate")
                .then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("errors[0].field", equalTo("keepPrices"));

        // Unknown source -> 404
        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"Inexistente\", \"keepPrices\": true}")
                .post("/api/v1/shopping-lists/" + UUID.randomUUID() + "/duplicate")
                .then()
                .statusCode(404)
                .contentType("application/problem+json");
    }

    @Test
    void shouldClearPurchasedItemsIdempotentlyAndEnforce422And404() {
        String listId = createList("Semana", null);
        String item1 = addItem(listId, "{\"name\": \"Maçã\"}");
        String item2 = addItem(listId, "{\"name\": \"Banana\"}");
        addItem(listId, "{\"name\": \"Pera\"}");
        setPurchased(listId, item1, true);
        setPurchased(listId, item2, true);
        Instant before = Instant.parse("2026-01-01T10:00:00Z");
        setListUpdatedAt(UUID.fromString(listId), before);

        given()
                .post("/api/v1/shopping-lists/" + listId + "/clear-purchased")
                .then()
                .statusCode(200)
                .body("removedCount", equalTo(2));

        Instant after = Instant.parse(
                given().get("/api/v1/shopping-lists/" + listId).then()
                        .body("totalItemsCount", equalTo(1))
                        .body("purchasedItemsCount", equalTo(0))
                        .body("items.name", contains("Pera"))
                        .extract().path("updatedAt"));
        assertThat(after).isAfter(before);

        // Idempotent second call -> removedCount: 0
        given()
                .post("/api/v1/shopping-lists/" + listId + "/clear-purchased")
                .then()
                .statusCode(200)
                .body("removedCount", equalTo(0));

        // COMPLETED list -> 422 leaving state intact
        String item4 = addItem(listId, "{\"name\": \"Uva\"}");
        setPurchased(listId, item4, true);
        given().patch("/api/v1/shopping-lists/" + listId + "/complete").then().statusCode(200);

        given()
                .post("/api/v1/shopping-lists/" + listId + "/clear-purchased")
                .then()
                .statusCode(422)
                .contentType("application/problem+json");

        given()
                .get("/api/v1/shopping-lists/" + listId)
                .then()
                .statusCode(200)
                .body("totalItemsCount", equalTo(2))
                .body("purchasedItemsCount", equalTo(1));

        // Unknown list -> 404
        given()
                .post("/api/v1/shopping-lists/" + UUID.randomUUID() + "/clear-purchased")
                .then()
                .statusCode(404)
                .contentType("application/problem+json");
    }

    @Test
    void shouldUncheckAllItemsIdempotentlyAndEnforce422And404() {
        String listId = createList("Churrasco", null);
        String item1 = addItem(listId, "{\"name\": \"Carvão\"}");
        String item2 = addItem(listId, "{\"name\": \"Sal grosso\"}");
        addItem(listId, "{\"name\": \"Picanha\"}");
        setPurchased(listId, item1, true);
        setPurchased(listId, item2, true);
        Instant before = Instant.parse("2026-01-01T10:00:00Z");
        setListUpdatedAt(UUID.fromString(listId), before);

        given()
                .post("/api/v1/shopping-lists/" + listId + "/uncheck-all")
                .then()
                .statusCode(200)
                .body("updatedCount", equalTo(2));

        Instant after = Instant.parse(
                given().get("/api/v1/shopping-lists/" + listId).then()
                        .body("totalItemsCount", equalTo(3))
                        .body("purchasedItemsCount", equalTo(0))
                        .body("items.purchased", contains(false, false, false))
                        .extract().path("updatedAt"));
        assertThat(after).isAfter(before);

        // Idempotent second call -> updatedCount: 0
        given()
                .post("/api/v1/shopping-lists/" + listId + "/uncheck-all")
                .then()
                .statusCode(200)
                .body("updatedCount", equalTo(0));

        // COMPLETED list -> 422 leaving state intact
        setPurchased(listId, item1, true);
        given().patch("/api/v1/shopping-lists/" + listId + "/complete").then().statusCode(200);

        given()
                .post("/api/v1/shopping-lists/" + listId + "/uncheck-all")
                .then()
                .statusCode(422)
                .contentType("application/problem+json");

        given()
                .get("/api/v1/shopping-lists/" + listId)
                .then()
                .statusCode(200)
                .body("purchasedItemsCount", equalTo(1));

        // Unknown list -> 404
        given()
                .post("/api/v1/shopping-lists/" + UUID.randomUUID() + "/uncheck-all")
                .then()
                .statusCode(404)
                .contentType("application/problem+json");
    }

    private String createList(String title, String notes) {
        String body = notes == null
                ? "{\"title\": \"" + title + "\"}"
                : "{\"title\": \"" + title + "\", \"notes\": \"" + notes + "\"}";
        return given()
                .contentType(ContentType.JSON)
                .body(body)
                .post("/api/v1/shopping-lists")
                .then()
                .statusCode(201)
                .extract().path("id");
    }

    private String addItem(String listId, String body) {
        return given()
                .contentType(ContentType.JSON)
                .body(body)
                .post("/api/v1/shopping-lists/" + listId + "/items")
                .then()
                .statusCode(201)
                .extract().path("id");
    }

    @Transactional
    void setListUpdatedAt(UUID listId, Instant updatedAt) {
        entityManager.createNativeQuery("UPDATE shopping_lists SET updated_at = :ts WHERE id = :id")
                .setParameter("ts", Timestamp.from(updatedAt))
                .setParameter("id", listId)
                .executeUpdate();
    }

    private void setPurchased(String listId, String itemId, boolean purchased) {
        given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": " + purchased + "}")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased")
                .then()
                .statusCode(200);
    }
}
