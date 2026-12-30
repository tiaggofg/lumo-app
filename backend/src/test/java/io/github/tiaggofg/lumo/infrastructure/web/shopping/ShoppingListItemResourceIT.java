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
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
class ShoppingListItemResourceIT {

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
    void shouldQuickAddWithDefaultsAllowDuplicateNamesAndTouchList() {
        String listId = createList("Mercado");
        Instant initialUpdatedAt = Instant.parse("2026-01-01T10:00:00Z");
        setListUpdatedAt(UUID.fromString(listId), initialUpdatedAt);

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name": "  Queijo  "}
                        """)
                .post("/api/v1/shopping-lists/" + listId + "/items")
                .then()
                .statusCode(201)
                .body("id", notNullValue())
                .body("shoppingListId", equalTo(listId))
                .body("name", equalTo("Queijo"))
                .body("quantity", equalTo(1))
                .body("unit", equalTo("UN"))
                .body("section", nullValue())
                .body("unitPrice", nullValue())
                .body("subtotal", nullValue())
                .body("purchased", equalTo(false))
                .body("notes", nullValue());

        // Duplicate item name permitted
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name": "Queijo", "notes": "Prato"}
                        """)
                .post("/api/v1/shopping-lists/" + listId + "/items")
                .then()
                .statusCode(201)
                .body("name", equalTo("Queijo"))
                .body("notes", equalTo("Prato"));

        Instant afterAddUpdatedAt = Instant.parse(
                given().get("/api/v1/shopping-lists/" + listId).then()
                        .body("totalItemsCount", equalTo(2))
                        .extract().path("updatedAt"));
        assertThat(afterAddUpdatedAt).isAfter(initialUpdatedAt);
    }

    @Test
    void shouldUpdateAllTenUnitsNormalizeBlankSectionAndDeleteItem() {
        String listId = createList("Casa");
        String itemId = addItem(listId, "{\"name\": \"Cabo\"}");

        List<String> units = List.of("UN", "KG", "G", "L", "ML", "PCT", "CX", "DZ", "M", "PAR");
        for (String unit : units) {
            given()
                    .contentType(ContentType.JSON)
                    .body("{\"name\": \"Cabo\", \"quantity\": 2, \"unit\": \"" + unit + "\", \"section\": \"  Reforma  \"}")
                    .put("/api/v1/shopping-lists/" + listId + "/items/" + itemId)
                    .then()
                    .statusCode(200)
                    .body("unit", equalTo(unit))
                    .body("section", equalTo("Reforma"));
        }

        // Blank section normalized to null
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name": "Cabo HDMI", "quantity": 1, "unit": "UN", "section": "   "}
                        """)
                .put("/api/v1/shopping-lists/" + listId + "/items/" + itemId)
                .then()
                .statusCode(200)
                .body("name", equalTo("Cabo HDMI"))
                .body("section", nullValue());

        given()
                .delete("/api/v1/shopping-lists/" + listId + "/items/" + itemId)
                .then()
                .statusCode(204);

        given()
                .get("/api/v1/shopping-lists/" + listId)
                .then()
                .statusCode(200)
                .body("totalItemsCount", equalTo(0));
    }

    @Test
    void shouldComputeHalfUpSubtotalAndDynamicListTotals() {
        String listId = createList("Açougue");

        String meatId = given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name": "Contra-filé", "quantity": 0.333, "unit": "KG", "unitPrice": 29.90}
                        """)
                .post("/api/v1/shopping-lists/" + listId + "/items")
                .then()
                .statusCode(201)
                .body("subtotal", equalTo(9.96f))
                .extract().path("id");

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name": "Suco", "quantity": 2, "unit": "L", "unitPrice": 10.50}
                        """)
                .post("/api/v1/shopping-lists/" + listId + "/items")
                .then()
                .statusCode(201)
                .body("subtotal", equalTo(21.0f));

        // Unpriced item excluded from pricedItemsCount and totals
        addItem(listId, "{\"name\": \"Tempero\"}");

        given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": true}")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + meatId + "/purchased")
                .then()
                .statusCode(200)
                .body("purchased", equalTo(true));

        given()
                .get("/api/v1/shopping-lists/" + listId)
                .then()
                .statusCode(200)
                .body("totalItemsCount", equalTo(3))
                .body("purchasedItemsCount", equalTo(1))
                .body("pricedItemsCount", equalTo(2))
                .body("cartTotal", equalTo(9.96f))
                .body("estimatedTotal", equalTo(30.96f));
    }

    @Test
    void shouldIdempotentlySetPurchasedTrueAndFalse() {
        String listId = createList("Padaria");
        String itemId = addItem(listId, "{\"name\": \"Pão francês\"}");
        Instant oldTs = Instant.parse("2026-01-01T10:00:00Z");
        setListUpdatedAt(UUID.fromString(listId), oldTs);
        setItemUpdatedAt(UUID.fromString(itemId), oldTs);

        String itemAfterFirst = given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": true}")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased")
                .then()
                .statusCode(200)
                .body("purchased", equalTo(true))
                .extract().path("updatedAt");
        String listAfterFirst = given().get("/api/v1/shopping-lists/" + listId).then().extract().path("updatedAt");
        assertThat(Instant.parse(itemAfterFirst)).isAfter(oldTs);
        assertThat(Instant.parse(listAfterFirst)).isAfter(oldTs);

        setListUpdatedAt(UUID.fromString(listId), oldTs);
        setItemUpdatedAt(UUID.fromString(itemId), oldTs);
        String itemAfterRepeat = given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": true}")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased")
                .then()
                .statusCode(200)
                .body("purchased", equalTo(true))
                .extract().path("updatedAt");
        assertThat(Instant.parse(itemAfterRepeat)).isAfter(oldTs);

        given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": false}")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased")
                .then()
                .statusCode(200)
                .body("purchased", equalTo(false));

        given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": false}")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased")
                .then()
                .statusCode(200)
                .body("purchased", equalTo(false));
    }

    @Test
    void shouldRejectInvalidBoundsUnitsAndMissingPurchasedWith400() {
        String listId = createList("Validação");
        String itemId = addItem(listId, "{\"name\": \"Ok\"}");

        assertBadRequest("{\"name\": \"  \"}", "/api/v1/shopping-lists/" + listId + "/items", "name", "POST");
        assertBadRequest("{\"name\": \"" + "a".repeat(161) + "\"}",
                "/api/v1/shopping-lists/" + listId + "/items", "name", "POST");
        assertBadRequest("{\"name\": \"A\", \"quantity\": 0}",
                "/api/v1/shopping-lists/" + listId + "/items", "quantity", "POST");
        assertBadRequest("{\"name\": \"A\", \"quantity\": 100000}",
                "/api/v1/shopping-lists/" + listId + "/items", "quantity", "POST");
        assertBadRequest("{\"name\": \"A\", \"quantity\": 1.2345}",
                "/api/v1/shopping-lists/" + listId + "/items", "quantity", "POST");
        assertBadRequest("{\"name\": \"A\", \"unit\": \"BOX\"}",
                "/api/v1/shopping-lists/" + listId + "/items", "unit", "POST");
        assertBadRequest("{\"name\": \"A\", \"section\": \"" + "s".repeat(61) + "\"}",
                "/api/v1/shopping-lists/" + listId + "/items", "section", "POST");
        assertBadRequest("{\"name\": \"A\", \"unitPrice\": -0.01}",
                "/api/v1/shopping-lists/" + listId + "/items", "unitPrice", "POST");
        assertBadRequest("{\"name\": \"A\", \"unitPrice\": 100000000.00}",
                "/api/v1/shopping-lists/" + listId + "/items", "unitPrice", "POST");
        assertBadRequest("{\"name\": \"A\", \"unitPrice\": 1.235}",
                "/api/v1/shopping-lists/" + listId + "/items", "unitPrice", "POST");
        assertBadRequest("{\"name\": \"A\", \"notes\": \"" + "n".repeat(301) + "\"}",
                "/api/v1/shopping-lists/" + listId + "/items", "notes", "POST");

        // PUT requires quantity and unit
        assertBadRequest("{\"name\": \"A\", \"quantity\": 1}",
                "/api/v1/shopping-lists/" + listId + "/items/" + itemId, "unit", "PUT");
        assertBadRequest("{\"name\": \"A\", \"unit\": \"UN\"}",
                "/api/v1/shopping-lists/" + listId + "/items/" + itemId, "quantity", "PUT");

        // Missing purchased boolean -> 400
        assertBadRequest("{}",
                "/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased", "purchased", "PATCH");

        // Null/empty request bodies -> 400 (not 500)
        given().contentType(ContentType.JSON).body("null")
                .post("/api/v1/shopping-lists/" + listId + "/items")
                .then().statusCode(400).contentType("application/problem+json");
        given().contentType(ContentType.JSON).body("null")
                .put("/api/v1/shopping-lists/" + listId + "/items/" + itemId)
                .then().statusCode(400).contentType("application/problem+json");
        given().contentType(ContentType.JSON).body("null")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased")
                .then().statusCode(400).contentType("application/problem+json");
    }

    @Test
    void shouldReturn404ForMissingListOrItemFromAnotherList() {
        String listA = createList("Lista A");
        String listB = createList("Lista B");
        String itemInB = addItem(listB, "{\"name\": \"Item B\"}");
        UUID missingList = UUID.randomUUID();

        given()
                .contentType(ContentType.JSON)
                .body("{\"name\": \"X\"}")
                .post("/api/v1/shopping-lists/" + missingList + "/items")
                .then()
                .statusCode(404)
                .contentType("application/problem+json");

        given()
                .contentType(ContentType.JSON)
                .body("{\"name\": \"Hack\", \"quantity\": 1, \"unit\": \"UN\"}")
                .put("/api/v1/shopping-lists/" + listA + "/items/" + itemInB)
                .then()
                .statusCode(404)
                .contentType("application/problem+json");

        given()
                .delete("/api/v1/shopping-lists/" + listA + "/items/" + itemInB)
                .then()
                .statusCode(404)
                .contentType("application/problem+json");

        given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": true}")
                .patch("/api/v1/shopping-lists/" + listA + "/items/" + itemInB + "/purchased")
                .then()
                .statusCode(404)
                .contentType("application/problem+json");
    }

    @Test
    void shouldRejectAllItemMutationsOnCompletedListWith422() {
        String listId = createList("Fechada");
        String itemId = addItem(listId, "{\"name\": \"Arroz\"}");
        given().patch("/api/v1/shopping-lists/" + listId + "/complete").then().statusCode(200);

        given()
                .contentType(ContentType.JSON)
                .body("{\"name\": \"Feijão\"}")
                .post("/api/v1/shopping-lists/" + listId + "/items")
                .then()
                .statusCode(422)
                .contentType("application/problem+json");

        given()
                .contentType(ContentType.JSON)
                .body("{\"name\": \"Arroz Integral\", \"quantity\": 2, \"unit\": \"KG\"}")
                .put("/api/v1/shopping-lists/" + listId + "/items/" + itemId)
                .then()
                .statusCode(422)
                .contentType("application/problem+json");

        given()
                .delete("/api/v1/shopping-lists/" + listId + "/items/" + itemId)
                .then()
                .statusCode(422)
                .contentType("application/problem+json");

        given()
                .contentType(ContentType.JSON)
                .body("{\"purchased\": true}")
                .patch("/api/v1/shopping-lists/" + listId + "/items/" + itemId + "/purchased")
                .then()
                .statusCode(422)
                .contentType("application/problem+json");

        // Verify persisted state untouched
        given()
                .get("/api/v1/shopping-lists/" + listId)
                .then()
                .statusCode(200)
                .body("totalItemsCount", equalTo(1))
                .body("items[0].name", equalTo("Arroz"))
                .body("items[0].purchased", equalTo(false));
    }

    private String createList(String title) {
        return given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"" + title + "\"}")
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

    @Transactional
    void setItemUpdatedAt(UUID itemId, Instant updatedAt) {
        entityManager.createNativeQuery("UPDATE shopping_list_items SET updated_at = :ts WHERE id = :id")
                .setParameter("ts", Timestamp.from(updatedAt))
                .setParameter("id", itemId)
                .executeUpdate();
    }

    private void assertBadRequest(String body, String path, String field, String method) {
        var req = given().contentType(ContentType.JSON).body(body);
        var resp = switch (method) {
            case "POST" -> req.post(path);
            case "PUT" -> req.put(path);
            case "PATCH" -> req.patch(path);
            default -> throw new IllegalArgumentException("Unsupported method: " + method);
        };
        resp.then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo(field));
    }
}
