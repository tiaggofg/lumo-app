package io.github.tiaggofg.lumo.infrastructure.openfinance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.github.tiaggofg.lumo.application.openfinance.PluggyClientPort;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.config.SmallRyeConfigBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
class PluggyHttpClientIT {

    private HttpServer server;
    private PluggyHttpClient client;
    private String baseUrl;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        client = createClient(baseUrl, 5);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldExerciseAllPluggyHttpEndpointsAndErrorMappings() {
        server.createContext("/auth", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (body.contains("bad")) {
                respond(exchange, 401, "{\"message\":\"invalid\"}");
            } else {
                respond(exchange, 200, "{\"apiKey\":\"api-key-it\"}");
            }
        });
        server.createContext("/connect_token", exchange -> respond(exchange, 200, "{\"accessToken\":\"ct-it\"}"));
        server.createContext("/items/item-1", exchange -> respond(exchange, 200,
                "{\"id\":\"item-1\",\"status\":\"UPDATED\",\"executionStatus\":\"SUCCESS\",\"connector\":{\"id\":201,\"name\":\"Nubank\"}}"));
        server.createContext("/items/missing", exchange -> respond(exchange, 404, "{}"));
        server.createContext("/accounts", exchange -> respond(exchange, 200, """
                {"results":[{"id":"acc-1","type":"CREDIT","subtype":"CREDIT_CARD","name":"UV","number":"4321","currencyCode":"BRL","balance":500.00,
                "creditData":{"creditLimit":5000.00,"availableCreditLimit":4500.00,"balanceCloseDate":"2026-12-05T00:00:00Z","balanceDueDate":"2026-12-12"}}]}
                """));
        server.createContext("/v2/transactions", exchange -> {
            String query = exchange.getRequestURI().getRawQuery();
            if (query != null && query.contains("pageSize")) {
                respond(exchange, 400, "{\"message\":\"pageSize is not supported on /v2/transactions\"}");
                return;
            }
            respond(exchange, 200, """
                    {"results":[{"id":"tx-1","description":"Mercado","merchant":{"name":"GPA"},"amount":-100.00,"type":"DEBIT","status":"POSTED",
                    "date":"2026-12-01T10:00:00Z","categoryId":"10010000","category":"Supermercados",
                    "creditCardMetadata":{"billId":"b1","installmentNumber":1,"totalInstallments":2}}],
                    "next":"https://api.pluggy.ai/v2/transactions?accountId=acc-1&after=cur2"}
                    """);
        });
        server.createContext("/bills", exchange -> {
            if (exchange.getRequestURI().getPath().endsWith("/transactions")) {
                respond(exchange, 200, "{\"results\":[{\"id\":\"btx-1\",\"descriptionRaw\":\"Uber\",\"amount\":20.00,\"type\":\"DEBIT\",\"status\":\"POSTED\",\"date\":\"2026-11-20\"}]}");
            } else {
                respond(exchange, 200, "{\"results\":[{\"id\":\"b1\",\"dueDate\":\"2026-12-10\",\"closeDate\":\"2026-12-03\",\"totalAmount\":200.00,\"status\":\"CLOSED\"}]}");
            }
        });
        server.createContext("/categories", exchange -> {
            String key = exchange.getRequestHeaders().getFirst("X-API-KEY");
            if ("rate-limit".equals(key)) {
                exchange.getResponseHeaders().add("Retry-After", "30");
                respond(exchange, 429, "{}");
            } else if ("server-err".equals(key)) {
                respond(exchange, 503, "{\"message\":\"Service unavailable\",\"codeDescription\":\"Maintenance\"}");
            } else if ("server-err-raw".equals(key)) {
                respond(exchange, 500, "not-json");
            } else if ("unauth".equals(key)) {
                respond(exchange, 401, "{}");
            } else if ("forbid".equals(key)) {
                respond(exchange, 403, "{\"message\":\"Forbidden\"}");
            } else if ("forbid-empty".equals(key)) {
                respond(exchange, 403, "");
            } else {
                respond(exchange, 200, "{\"results\":[{\"id\":\"10010000\",\"description\":\"Groceries\",\"descriptionTranslated\":\"Supermercados\",\"parentId\":\"10000000\"}]}");
            }
        });

        assertThat(client.authenticate(UUID.randomUUID(), "good")).isEqualTo("api-key-it");
        assertThatThrownBy(() -> client.authenticate(UUID.randomUUID(), "bad"))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThat(client.createConnectToken("k", "item-1")).isEqualTo("ct-it");
        assertThat(client.getItem("k", "item-1").connectorName()).isEqualTo("Nubank");
        assertThat(client.triggerItemRefresh("k", "item-1").id()).isEqualTo("item-1");
        assertThatThrownBy(() -> client.getItem("k", "missing")).isInstanceOf(ResourceNotFoundException.class);
        assertThat(client.listAccounts("k", "item-1")).hasSize(1);

        PluggyClientPort.PluggyTransactionsPage page = client.listTransactionsV2("k", "acc-1", LocalDate.of(2026, 9, 1), "cur1");
        assertThat(page.nextAfterCursor()).isEqualTo("cur2");
        assertThat(page.results()).hasSize(1);

        List<PluggyClientPort.PluggyBillPayload> bills = client.listBills("k", "acc-1");
        assertThat(bills).hasSize(1);
        assertThat(client.listBillTransactions("k", "b1")).hasSize(1);
        assertThat(client.listCategories("k")).hasSize(1);

        assertThatThrownBy(() -> client.listCategories("rate-limit")).isInstanceOf(PluggyGatewayException.class);
        assertThatThrownBy(() -> client.listCategories("server-err"))
                .isInstanceOf(PluggyGatewayException.class)
                .hasMessageContaining("Maintenance");
        assertThatThrownBy(() -> client.listCategories("server-err-raw")).isInstanceOf(PluggyGatewayException.class);
        assertThatThrownBy(() -> client.listCategories("unauth")).isInstanceOf(PluggyGatewayException.class);
        assertThatThrownBy(() -> client.listCategories("forbid"))
                .isInstanceOf(PluggyGatewayException.class)
                .hasMessageContaining("Forbidden");
        assertThatThrownBy(() -> client.listCategories("forbid-empty")).isInstanceOf(PluggyGatewayException.class);
    }

    private PluggyHttpClient createClient(String url, int timeoutSeconds) {
        OpenFinanceConfig cfg = new SmallRyeConfigBuilder()
                .withMapping(OpenFinanceConfig.class)
                .withDefaultValues(Map.of(
                        "lumo.open-finance.base-url", url,
                        "lumo.open-finance.http-timeout-seconds", String.valueOf(timeoutSeconds)
                ))
                .build()
                .getConfigMapping(OpenFinanceConfig.class);
        return new PluggyHttpClient(cfg, new ObjectMapper());
    }

    private void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
