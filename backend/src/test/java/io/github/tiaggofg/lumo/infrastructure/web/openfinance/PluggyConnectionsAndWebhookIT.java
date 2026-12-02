package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

@QuarkusTest
class PluggyConnectionsAndWebhookIT {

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
    void shouldRequireAuthenticationOnOpenFinanceManagementEndpoints() {
        RestAssured.requestSpecification = null;
        given()
                .when()
                .get("/api/v1/open-finance/connections")
                .then()
                .statusCode(401)
                .contentType(containsString("application/problem+json"));
    }

    @Test
    void shouldCreateConnectionEncryptingSecretsAndNeverExposingThem() {
        UUID clientId = UUID.randomUUID();
        String responseBody = given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "label": "Meu Pluggy Principal",
                          "clientId": "%s",
                          "clientSecret": "super-secret-plain",
                          "webhookSecret": "whsec-plain-123"
                        }
                        """.formatted(clientId))
                .when()
                .post("/api/v1/open-finance/connections")
                .then()
                .statusCode(201)
                .body("id", notNullValue())
                .body("label", equalTo("Meu Pluggy Principal"))
                .body("hasClientSecret", equalTo(true))
                .body("hasWebhookSecret", equalTo(true))
                .body("webhookUrl", containsString("/api/v1/open-finance/webhooks/pluggy/"))
                .extract().asString();

        assertThat(responseBody).doesNotContain("super-secret-plain");
        assertThat(responseBody).doesNotContain("whsec-plain-123");

        String storedCipher = (String) entityManager.createNativeQuery(
                "SELECT client_secret_enc FROM pluggy_connections WHERE client_id = :cid")
                .setParameter("cid", clientId)
                .getSingleResult();
        assertThat(storedCipher).startsWith("v1:").doesNotContain("super-secret-plain");
    }

    @Test
    void shouldRejectInvalidPluggyCredentialsWith422WithoutPersisting() {
        UUID clientId = UUID.randomUUID();
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "label": "Inválida",
                          "clientId": "%s",
                          "clientSecret": "invalid-secret"
                        }
                        """.formatted(clientId))
                .when()
                .post("/api/v1/open-finance/connections")
                .then()
                .statusCode(422)
                .contentType(containsString("application/problem+json"));

        long count = ((Number) entityManager.createNativeQuery("SELECT COUNT(*) FROM pluggy_connections").getSingleResult()).longValue();
        assertThat(count).isZero();
    }

    @Test
    void shouldUpdateConnectionPreservingSecretsWhenOmitted() {
        String connId = createDefaultConnection("whsec-keep");

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "label": "Nome Atualizado"
                        }
                        """)
                .when()
                .put("/api/v1/open-finance/connections/" + connId)
                .then()
                .statusCode(200)
                .body("label", equalTo("Nome Atualizado"))
                .body("hasWebhookSecret", equalTo(true));
    }

    @Test
    void shouldGenerateConnectTokenForNewAndExistingItem() {
        String connId = createDefaultConnection(null);

        given()
                .contentType(ContentType.JSON)
                .when()
                .post("/api/v1/open-finance/connections/" + connId + "/connect-token")
                .then()
                .statusCode(200)
                .body("accessToken", equalTo("stub-connect-token-new"));
    }

    @Test
    void shouldLinkItemSyncAndRejectDuplicateItemWith409() {
        String connId = createDefaultConnection(null);
        String extItemId = UUID.randomUUID().toString();

        String itemId = given()
                .contentType(ContentType.JSON)
                .body("""
                        { "itemId": "%s" }
                        """.formatted(extItemId))
                .when()
                .post("/api/v1/open-finance/connections/" + connId + "/items")
                .then()
                .statusCode(201)
                .body("item.connectorName", equalTo("Nubank"))
                .body("initialSync.accountsSynced", equalTo(2))
                .extract().path("item.id");

        // Duplicate itemId -> 409
        given()
                .contentType(ContentType.JSON)
                .body("""
                        { "itemId": "%s" }
                        """.formatted(extItemId))
                .when()
                .post("/api/v1/open-finance/connections/" + connId + "/items")
                .then()
                .statusCode(409);

        // Manual sync + cooldown check
        given()
                .when()
                .post("/api/v1/open-finance/items/" + itemId + "/sync?remoteRefresh=true")
                .then()
                .statusCode(200)
                .body("remoteRefreshTriggered", equalTo(true));

        given()
                .when()
                .post("/api/v1/open-finance/items/" + itemId + "/sync?remoteRefresh=true")
                .then()
                .statusCode(200)
                .body("remoteRefreshTriggered", equalTo(false));
    }

    @Test
    void shouldAcceptSignedWebhookWithoutAuthCookieAndRejectInvalidOrExpiredSignature() {
        String webhookSecret = "whsec_live_123456";
        String connId = createDefaultConnection(webhookSecret);
        String payload = "{\"event\":\"item/updated\",\"eventId\":\"evt-it-1\",\"itemId\":\"" + UUID.randomUUID() + "\"}";
        byte[] raw = payload.getBytes(StandardCharsets.UTF_8);
        long nowTs = Instant.now().getEpochSecond();
        String validSig = "t=" + nowTs + ",v1=" + HmacPluggyWebhookSignatureVerifier.computeSignatureHex(nowTs, raw, webhookSecret);

        // Remove auth cookie to prove webhook does not require lumo_access
        RestAssured.requestSpecification = null;

        given()
                .contentType(ContentType.JSON)
                .header("X-Pluggy-Signature", validSig)
                .body(payload)
                .when()
                .post("/api/v1/open-finance/webhooks/pluggy/" + connId)
                .then()
                .statusCode(200)
                .body("duplicate", equalTo(false));

        // Same eventId -> duplicate ignored idempotently
        given()
                .contentType(ContentType.JSON)
                .header("X-Pluggy-Signature", validSig)
                .body(payload)
                .when()
                .post("/api/v1/open-finance/webhooks/pluggy/" + connId)
                .then()
                .statusCode(200)
                .body("duplicate", equalTo(true));

        // Tampered signature -> 401
        given()
                .contentType(ContentType.JSON)
                .header("X-Pluggy-Signature", "t=" + nowTs + ",v1=0000deadbeef")
                .body(payload)
                .when()
                .post("/api/v1/open-finance/webhooks/pluggy/" + connId)
                .then()
                .statusCode(401)
                .contentType(containsString("application/problem+json"));

        // Expired timestamp (> 5 min) -> 401
        long oldTs = nowTs - 400;
        String expiredSig = "t=" + oldTs + ",v1=" + HmacPluggyWebhookSignatureVerifier.computeSignatureHex(oldTs, raw, webhookSecret);
        given()
                .contentType(ContentType.JSON)
                .header("X-Pluggy-Signature", expiredSig)
                .body(payload)
                .when()
                .post("/api/v1/open-finance/webhooks/pluggy/" + connId)
                .then()
                .statusCode(401);
    }

    @Test
    void shouldRejectWebhookWhenConnectionHasNoWebhookSecretConfigured() {
        String connId = createDefaultConnection(null);
        RestAssured.requestSpecification = null;

        given()
                .contentType(ContentType.JSON)
                .header("X-Pluggy-Signature", "t=" + Instant.now().getEpochSecond() + ",v1=abcd")
                .body("{\"event\":\"item/updated\"}")
                .when()
                .post("/api/v1/open-finance/webhooks/pluggy/" + connId)
                .then()
                .statusCode(401);
    }

    @Test
    void shouldSyncAllActiveItems() {
        String connId = createDefaultConnection(null);
        given()
                .contentType(ContentType.JSON)
                .body("{\"itemId\":\"" + UUID.randomUUID() + "\"}")
                .when()
                .post("/api/v1/open-finance/connections/" + connId + "/items")
                .then()
                .statusCode(201);

        given()
                .when()
                .post("/api/v1/open-finance/sync")
                .then()
                .statusCode(200)
                .body("totalItems", equalTo(1))
                .body("succeededCount", equalTo(1))
                .body("failedCount", equalTo(0));
    }

    @Test
    void shouldDeleteConnectionAndItemCleanly() {
        String connId = createDefaultConnection(null);
        String itemId = given()
                .contentType(ContentType.JSON)
                .body("{\"itemId\":\"" + UUID.randomUUID() + "\"}")
                .when()
                .post("/api/v1/open-finance/connections/" + connId + "/items")
                .then()
                .statusCode(201)
                .extract().path("item.id");

        given().when().delete("/api/v1/open-finance/items/" + itemId).then().statusCode(204);
        given().when().delete("/api/v1/open-finance/connections/" + connId).then().statusCode(204);

        given()
                .when()
                .get("/api/v1/open-finance/connections")
                .then()
                .statusCode(200)
                .body("encryptionConfigured", equalTo(true))
                .body("connections.size()", equalTo(0));
    }

    private String createDefaultConnection(String webhookSecret) {
        String whJson = webhookSecret != null ? ", \"webhookSecret\": \"" + webhookSecret + "\"" : "";
        return given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "label": "Conexão Teste",
                          "clientId": "%s",
                          "clientSecret": "valid-secret"%s
                        }
                        """.formatted(UUID.randomUUID(), whJson))
                .when()
                .post("/api/v1/open-finance/connections")
                .then()
                .statusCode(201)
                .extract().path("id");
    }
}
