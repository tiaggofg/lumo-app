package io.github.tiaggofg.lumo.infrastructure.openfinance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.github.tiaggofg.lumo.application.openfinance.PluggyClientPort;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PluggyHttpClientTest {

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
    void shouldAuthenticateAndReturnApiKey() {
        server.createContext("/auth", exchange -> respond(exchange, 200, "{\"apiKey\":\"api-key-123\"}"));
        String apiKey = client.authenticate(UUID.randomUUID(), "secret-123");
        assertThat(apiKey).isEqualTo("api-key-123");
    }

    @Test
    void shouldThrowBusinessRuleViolationWhenAuthReturns401Or403() {
        server.createContext("/auth", exchange -> respond(exchange, 401, "{\"message\":\"invalid\"}"));
        assertThatThrownBy(() -> client.authenticate(UUID.randomUUID(), "wrong"))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void shouldCreateConnectTokenWithOptionalItemId() {
        AtomicReference<String> receivedHeader = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();
        server.createContext("/connect_token", exchange -> {
            receivedHeader.set(exchange.getRequestHeaders().getFirst("X-API-KEY"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 200, "{\"accessToken\":\"ct-token-abc\"}");
        });

        String token = client.createConnectToken("my-api-key", "item-99");
        assertThat(token).isEqualTo("ct-token-abc");
        assertThat(receivedHeader.get()).isEqualTo("my-api-key");
        assertThat(receivedBody.get()).contains("item-99");
    }

    @Test
    void shouldGetAndRefreshItem() {
        server.createContext("/items/item-1", exchange -> respond(exchange, 200, """
                {
                  "id": "item-1",
                  "status": "UPDATED",
                  "executionStatus": "SUCCESS",
                  "connector": { "id": 201, "name": "Nubank" }
                }
                """));

        PluggyClientPort.PluggyItemPayload item = client.getItem("k", "item-1");
        assertThat(item.connectorName()).isEqualTo("Nubank");
        assertThat(item.connectorId()).isEqualTo(201);

        PluggyClientPort.PluggyItemPayload refreshed = client.triggerItemRefresh("k", "item-1");
        assertThat(refreshed.executionStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void shouldListAccountsIncludingCreditCardMetadata() {
        server.createContext("/accounts", exchange -> respond(exchange, 200, """
                {
                  "results": [
                    {
                      "id": "acc-1",
                      "type": "CREDIT",
                      "subtype": "CREDIT_CARD",
                      "name": "Nubank UV",
                      "number": "1234",
                      "currencyCode": "BRL",
                      "balance": 1250.50,
                      "creditData": {
                        "creditLimit": 10000.00,
                        "availableCreditLimit": 8749.50,
                        "balanceCloseDate": "2026-12-05T00:00:00.000Z",
                        "balanceDueDate": "2026-12-12T00:00:00.000Z"
                      }
                    }
                  ]
                }
                """));

        List<PluggyClientPort.PluggyAccountPayload> accounts = client.listAccounts("k", "item-1");
        assertThat(accounts).hasSize(1);
        assertThat(accounts.getFirst().creditLimit()).isEqualByComparingTo("10000.00");
        assertThat(accounts.getFirst().balanceDueDate()).isEqualTo(LocalDate.of(2026, 12, 12));
    }

    @Test
    void shouldListTransactionsV2WithCursorPagination() {
        AtomicReference<String> receivedQuery = new AtomicReference<>();
        server.createContext("/v2/transactions", exchange -> {
            receivedQuery.set(exchange.getRequestURI().getQuery());
            respond(exchange, 200, """
                    {
                      "results": [
                        {
                          "id": "tx-1",
                          "description": "Supermercado",
                          "merchant": { "name": "Carrefour" },
                          "amount": -120.50,
                          "type": "DEBIT",
                          "status": "POSTED",
                          "date": "2026-12-01T10:00:00.000Z",
                          "categoryId": "10010000",
                          "category": "Supermercados",
                          "creditCardMetadata": {
                            "billId": "bill-1",
                            "installmentNumber": 2,
                            "totalInstallments": 5
                          }
                        }
                      ],
                      "next": "https://api.pluggy.ai/v2/transactions?accountId=acc-1&after=cursor-page-2"
                    }
                    """);
        });

        PluggyClientPort.PluggyTransactionsPage page = client.listTransactionsV2("k", "acc-1", LocalDate.of(2026, 9, 1), null);
        assertThat(receivedQuery.get()).contains("accountId=acc-1").contains("dateFrom=2026-09-01");
        assertThat(page.nextAfterCursor()).isEqualTo("cursor-page-2");
        assertThat(page.results()).hasSize(1);
        assertThat(page.results().getFirst().merchantName()).isEqualTo("Carrefour");
        assertThat(page.results().getFirst().installmentNumber()).isEqualTo(2);
    }

    @Test
    void shouldListBillsAndBillTransactions() {
        server.createContext("/bills", exchange -> {
            if (exchange.getRequestURI().getPath().endsWith("/transactions")) {
                respond(exchange, 200, "{\"results\":[{\"id\":\"btx-1\",\"description\":\"Uber\",\"amount\":25.00,\"type\":\"DEBIT\",\"status\":\"POSTED\",\"date\":\"2026-11-20\"}]}");
            } else {
                respond(exchange, 200, "{\"results\":[{\"id\":\"bill-1\",\"dueDate\":\"2026-12-10\",\"closeDate\":\"2026-12-03\",\"totalAmount\":890.00,\"status\":\"CLOSED\"}]}");
            }
        });

        List<PluggyClientPort.PluggyBillPayload> bills = client.listBills("k", "acc-cc");
        assertThat(bills).hasSize(1);
        assertThat(bills.getFirst().totalAmount()).isEqualByComparingTo("890.00");

        List<PluggyClientPort.PluggyTransactionPayload> billTxs = client.listBillTransactions("k", "bill-1");
        assertThat(billTxs).hasSize(1);
        assertThat(billTxs.getFirst().description()).isEqualTo("Uber");
    }

    @Test
    void shouldListPluggyCategories() {
        server.createContext("/categories", exchange -> respond(exchange, 200, """
                { "results": [{ "id": "10010000", "description": "Groceries", "descriptionTranslated": "Supermercados", "parentId": "10000000" }] }
                """));

        List<PluggyClientPort.PluggyCategoryPayload> cats = client.listCategories("k");
        assertThat(cats).hasSize(1);
        assertThat(cats.getFirst().descriptionTranslated()).isEqualTo("Supermercados");
    }

    @Test
    void shouldPropagate429WithRetryAfterHeader() {
        server.createContext("/accounts", exchange -> {
            exchange.getResponseHeaders().add("Retry-After", "30");
            respond(exchange, 429, "{\"message\":\"rate limited\"}");
        });

        assertThatThrownBy(() -> client.listAccounts("k", "item-1"))
                .isInstanceOf(PluggyGatewayException.class)
                .satisfies(ex -> {
                    PluggyGatewayException gateway = (PluggyGatewayException) ex;
                    assertThat(gateway.getHttpStatus()).isEqualTo(429);
                    assertThat(gateway.getRetryAfterSeconds()).isEqualTo(30);
                });
    }

    @Test
    void shouldPropagate404AsResourceNotFound() {
        server.createContext("/items/missing", exchange -> respond(exchange, 404, "{\"message\":\"not found\"}"));
        assertThatThrownBy(() -> client.getItem("k", "missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldPropagate5xxAs502BadGatewayAnd401As401Gateway() {
        server.createContext("/categories", exchange -> respond(exchange, 503, "{\"message\":\"down\"}"));
        assertThatThrownBy(() -> client.listCategories("k"))
                .isInstanceOf(PluggyGatewayException.class)
                .satisfies(ex -> assertThat(((PluggyGatewayException) ex).getHttpStatus()).isEqualTo(502));

        server.createContext("/bills", exchange -> respond(exchange, 401, "{\"message\":\"expired\"}"));
        assertThatThrownBy(() -> client.listBills("k", "acc-1"))
                .isInstanceOf(PluggyGatewayException.class)
                .satisfies(ex -> assertThat(((PluggyGatewayException) ex).getHttpStatus()).isEqualTo(401));
    }

    @Test
    void shouldMapTimeoutTo504GatewayTimeout() {
        PluggyHttpClient shortTimeoutClient = createClient(baseUrl, 1);
        server.createContext("/categories", exchange -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            respond(exchange, 200, "{\"results\":[]}");
        });

        assertThatThrownBy(() -> shortTimeoutClient.listCategories("k"))
                .isInstanceOf(PluggyGatewayException.class)
                .satisfies(ex -> assertThat(((PluggyGatewayException) ex).getHttpStatus()).isEqualTo(504));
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
