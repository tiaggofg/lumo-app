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

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

@QuarkusTest
class ShoppingListResourceIT {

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
    void shouldCreateListWithZeroedSummaryAndRejectInvalidPayloads() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"title": "  Mercado Mensal  ", "notes": "  Levar caixas  "}
                        """)
                .when()
                .post("/api/v1/shopping-lists")
                .then()
                .statusCode(201)
                .body("id", notNullValue())
                .body("title", equalTo("Mercado Mensal"))
                .body("notes", equalTo("Levar caixas"))
                .body("status", equalTo("ACTIVE"))
                .body("totalItemsCount", equalTo(0))
                .body("purchasedItemsCount", equalTo(0))
                .body("pricedItemsCount", equalTo(0))
                .body("cartTotal", equalTo(0.0f))
                .body("estimatedTotal", equalTo(0.0f))
                .body("completedAt", nullValue())
                .body("createdAt", notNullValue())
                .body("updatedAt", notNullValue());

        // Blank title -> 400 RFC 9457
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"title": "   "}
                        """)
                .when()
                .post("/api/v1/shopping-lists")
                .then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo("title"));

        // Title > 120 chars -> 400 RFC 9457
        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"" + "a".repeat(121) + "\"}")
                .when()
                .post("/api/v1/shopping-lists")
                .then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("errors[0].field", equalTo("title"));

        // Notes > 500 chars -> 400 RFC 9457
        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"Ok\", \"notes\": \"" + "n".repeat(501) + "\"}")
                .when()
                .post("/api/v1/shopping-lists")
                .then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("errors[0].field", equalTo("notes"));

        // Invalid status query param -> 400 RFC 9457
        given()
                .queryParam("status", "ARCHIVED")
                .when()
                .get("/api/v1/shopping-lists")
                .then()
                .statusCode(400)
                .contentType("application/problem+json")
                .body("status", equalTo(400))
                .body("errors[0].field", equalTo("status"));
    }

    @Test
    void shouldFilterAndOrderListsAndReturnDetailWithOrderedItems() {
        String olderActiveId = createList("Ativa Antiga", null);
        String newerActiveId = createList("Ativa Recente", "obs");
        String olderCompletedId = createList("Concluída Antiga", null);
        String newerCompletedId = createList("Concluída Recente", null);

        Instant base = Instant.parse("2026-12-01T10:00:00Z");
        updateTimestamps(UUID.fromString(olderActiveId), "ACTIVE", null, base, base.plusSeconds(10));
        updateTimestamps(UUID.fromString(newerActiveId), "ACTIVE", null, base, base.plusSeconds(30));
        updateTimestamps(UUID.fromString(olderCompletedId), "COMPLETED", base.plusSeconds(20), base, base.plusSeconds(50));
        updateTimestamps(UUID.fromString(newerCompletedId), "COMPLETED", base.plusSeconds(40), base, base.plusSeconds(40));

        insertItem(UUID.fromString(newerActiveId), "Segundo", new BigDecimal("1"), "UN", false, base.plusSeconds(2));
        insertItem(UUID.fromString(newerActiveId), "Primeiro", new BigDecimal("2"), "KG", true, base.plusSeconds(1));

        given()
                .queryParam("status", "ACTIVE")
                .when()
                .get("/api/v1/shopping-lists")
                .then()
                .statusCode(200)
                .body("title", contains("Ativa Recente", "Ativa Antiga"));

        given()
                .queryParam("status", "COMPLETED")
                .when()
                .get("/api/v1/shopping-lists")
                .then()
                .statusCode(200)
                .body("title", contains("Concluída Recente", "Concluída Antiga"));

        given()
                .when()
                .get("/api/v1/shopping-lists/" + newerActiveId)
                .then()
                .statusCode(200)
                .body("totalItemsCount", equalTo(2))
                .body("purchasedItemsCount", equalTo(1))
                .body("items.name", contains("Primeiro", "Segundo"));

        given()
                .when()
                .get("/api/v1/shopping-lists/" + UUID.randomUUID())
                .then()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("status", equalTo(404));
    }

    @Test
    void shouldUpdateCompleteBlockReadOnlyReopenAndCascadeDelete() {
        String id = createList("Feira", "Sábado");
        insertItem(UUID.fromString(id), "Tomate", new BigDecimal("1.5"), "KG", false, Instant.parse("2026-12-01T10:00:00Z"));

        // Update active list -> 200
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"title": "Feira de Domingo", "notes": "   "}
                        """)
                .when()
                .put("/api/v1/shopping-lists/" + id)
                .then()
                .statusCode(200)
                .body("title", equalTo("Feira de Domingo"))
                .body("notes", nullValue());

        // Complete even with unpurchased items -> 200
        given()
                .when()
                .patch("/api/v1/shopping-lists/" + id + "/complete")
                .then()
                .statusCode(200)
                .body("status", equalTo("COMPLETED"))
                .body("completedAt", notNullValue())
                .body("totalItemsCount", equalTo(1))
                .body("purchasedItemsCount", equalTo(0));

        // Double complete -> 422 RFC 9457
        given()
                .when()
                .patch("/api/v1/shopping-lists/" + id + "/complete")
                .then()
                .statusCode(422)
                .contentType("application/problem+json")
                .body("status", equalTo(422));

        // Update completed list -> 422 without changing title
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"title": "Alterada"}
                        """)
                .when()
                .put("/api/v1/shopping-lists/" + id)
                .then()
                .statusCode(422)
                .contentType("application/problem+json")
                .body("status", equalTo(422));

        given()
                .when()
                .get("/api/v1/shopping-lists/" + id)
                .then()
                .statusCode(200)
                .body("title", equalTo("Feira de Domingo"));

        // Reopen -> 200
        given()
                .when()
                .patch("/api/v1/shopping-lists/" + id + "/reopen")
                .then()
                .statusCode(200)
                .body("status", equalTo("ACTIVE"))
                .body("completedAt", nullValue());

        // Double reopen -> 422 RFC 9457
        given()
                .when()
                .patch("/api/v1/shopping-lists/" + id + "/reopen")
                .then()
                .statusCode(422)
                .contentType("application/problem+json")
                .body("status", equalTo(422));

        // Complete again and verify DELETE works on COMPLETED and cascades items
        given().patch("/api/v1/shopping-lists/" + id + "/complete").then().statusCode(200);
        given().delete("/api/v1/shopping-lists/" + id).then().statusCode(204);
        assertThat(countItemsForList(UUID.fromString(id))).isZero();

        // Deleting missing list -> 404 RFC 9457
        given()
                .delete("/api/v1/shopping-lists/" + id)
                .then()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("status", equalTo(404));
    }

    @Test
    void shouldReturn404ForLifecycleOperationsOnUnknownList() {
        UUID unknown = UUID.randomUUID();
        given()
                .contentType(ContentType.JSON)
                .body("{\"title\": \"X\"}")
                .put("/api/v1/shopping-lists/" + unknown)
                .then()
                .statusCode(404)
                .contentType("application/problem+json");
        given()
                .patch("/api/v1/shopping-lists/" + unknown + "/complete")
                .then()
                .statusCode(404)
                .contentType("application/problem+json");
        given()
                .patch("/api/v1/shopping-lists/" + unknown + "/reopen")
                .then()
                .statusCode(404)
                .contentType("application/problem+json");
        given()
                .get("/api/v1/shopping-lists/" + unknown)
                .then()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("items", nullValue())
                .body("status", equalTo(404));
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

    @Transactional
    void updateTimestamps(UUID id, String status, Instant completedAt, Instant createdAt, Instant updatedAt) {
        entityManager.createNativeQuery("""
                        UPDATE shopping_lists
                        SET status = :status, completed_at = :completedAt, created_at = :createdAt, updated_at = :updatedAt
                        WHERE id = :id
                        """)
                .setParameter("status", status)
                .setParameter("completedAt", completedAt == null ? null : Timestamp.from(completedAt))
                .setParameter("createdAt", Timestamp.from(createdAt))
                .setParameter("updatedAt", Timestamp.from(updatedAt))
                .setParameter("id", id)
                .executeUpdate();
    }

    @Transactional
    void insertItem(UUID listId, String name, BigDecimal quantity, String unit, boolean purchased, Instant createdAt) {
        entityManager.createNativeQuery("""
                        INSERT INTO shopping_list_items (id, shopping_list_id, name, quantity, unit, purchased, created_at, updated_at)
                        VALUES (:id, :listId, :name, :qty, :unit, :purchased, :createdAt, :updatedAt)
                        """)
                .setParameter("id", UUID.randomUUID())
                .setParameter("listId", listId)
                .setParameter("name", name)
                .setParameter("qty", quantity)
                .setParameter("unit", unit)
                .setParameter("purchased", purchased)
                .setParameter("createdAt", Timestamp.from(createdAt))
                .setParameter("updatedAt", Timestamp.from(createdAt))
                .executeUpdate();
    }

    long countItemsForList(UUID listId) {
        Number count = (Number) entityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM shopping_list_items WHERE shopping_list_id = :id")
                .setParameter("id", listId)
                .getSingleResult();
        return count.longValue();
    }
}
