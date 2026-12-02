package io.github.tiaggofg.lumo.infrastructure.openfinance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.tiaggofg.lumo.application.openfinance.PluggyClientPort;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@ApplicationScoped
public class PluggyHttpClient implements PluggyClientPort {

    private static final Logger LOG = Logger.getLogger(PluggyHttpClient.class);

    private final OpenFinanceConfig config;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Inject
    public PluggyHttpClient(OpenFinanceConfig config, ObjectMapper objectMapper) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, config.httpTimeoutSeconds())))
                .build();
    }

    @Override
    public String authenticate(UUID clientId, String clientSecret) {
        Map<String, Object> body = Map.of(
                "clientId", clientId.toString(),
                "clientSecret", clientSecret
        );
        HttpResponse<String> response = sendJson("POST", "/auth", null, body);
        if (response.statusCode() == 401 || response.statusCode() == 403) {
            throw new BusinessRuleViolationException("Credenciais Pluggy inválidas (clientId/clientSecret rejeitados).");
        }
        ensureSuccess(response, "POST /auth");
        JsonNode root = parseJson(response.body(), "POST /auth");
        String apiKey = textOrNull(root, "apiKey");
        if (apiKey == null || apiKey.isBlank()) {
            throw new PluggyGatewayException(502, "Pluggy /auth response did not include apiKey.");
        }
        return apiKey;
    }

    @Override
    public String createConnectToken(String apiKey, String externalItemIdOrNull) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (externalItemIdOrNull != null && !externalItemIdOrNull.isBlank()) {
            body.put("itemId", externalItemIdOrNull.trim());
        }
        HttpResponse<String> response = sendJson("POST", "/connect_token", apiKey, body);
        ensureSuccess(response, "POST /connect_token");
        JsonNode root = parseJson(response.body(), "POST /connect_token");
        String accessToken = textOrNull(root, "accessToken");
        if (accessToken == null || accessToken.isBlank()) {
            throw new PluggyGatewayException(502, "Pluggy /connect_token response did not include accessToken.");
        }
        return accessToken;
    }

    @Override
    public PluggyItemPayload getItem(String apiKey, String externalItemId) {
        String path = "/items/" + urlEncode(externalItemId);
        HttpResponse<String> response = sendGet(path, apiKey);
        ensureSuccess(response, "GET /items/{id}");
        return parseItem(parseJson(response.body(), "GET /items/{id}"));
    }

    @Override
    public PluggyItemPayload triggerItemRefresh(String apiKey, String externalItemId) {
        String path = "/items/" + urlEncode(externalItemId);
        HttpResponse<String> response = sendJson("PATCH", path, apiKey, Map.of());
        ensureSuccess(response, "PATCH /items/{id}");
        return parseItem(parseJson(response.body(), "PATCH /items/{id}"));
    }

    @Override
    public List<PluggyAccountPayload> listAccounts(String apiKey, String externalItemId) {
        String path = "/accounts?itemId=" + urlEncode(externalItemId);
        HttpResponse<String> response = sendGet(path, apiKey);
        ensureSuccess(response, "GET /accounts");
        JsonNode root = parseJson(response.body(), "GET /accounts");
        JsonNode results = root.path("results");
        List<PluggyAccountPayload> accounts = new ArrayList<>();
        if (results.isArray()) {
            for (JsonNode node : results) {
                JsonNode creditData = node.path("creditData");
                accounts.add(new PluggyAccountPayload(
                        textOrNull(node, "id"),
                        textOrNull(node, "type"),
                        textOrNull(node, "subtype"),
                        textOrNull(node, "name"),
                        textOrNull(node, "number"),
                        textOrNull(node, "currencyCode"),
                        decimalOrNull(node, "balance"),
                        decimalOrNull(creditData, "creditLimit"),
                        decimalOrNull(creditData, "availableCreditLimit"),
                        localDateOrNull(creditData, "balanceCloseDate"),
                        localDateOrNull(creditData, "balanceDueDate")
                ));
            }
        }
        return accounts;
    }

    @Override
    public PluggyTransactionsPage listTransactionsV2(String apiKey, String externalAccountId, LocalDate dateFrom, String afterCursor) {
        StringBuilder path = new StringBuilder("/v2/transactions?accountId=")
                .append(urlEncode(externalAccountId));
        if (dateFrom != null) {
            path.append("&dateFrom=").append(urlEncode(dateFrom.toString()));
        }
        if (afterCursor != null && !afterCursor.isBlank()) {
            path.append("&after=").append(urlEncode(afterCursor));
        }
        HttpResponse<String> response = sendGet(path.toString(), apiKey);
        ensureSuccess(response, "GET /v2/transactions");
        JsonNode root = parseJson(response.body(), "GET /v2/transactions");
        List<PluggyTransactionPayload> transactions = parseTransactionsArray(root.path("results"));
        String nextCursor = extractNextCursor(textOrNull(root, "next"));
        return new PluggyTransactionsPage(transactions, nextCursor);
    }

    @Override
    public List<PluggyBillPayload> listBills(String apiKey, String externalAccountId) {
        String path = "/bills?accountId=" + urlEncode(externalAccountId);
        HttpResponse<String> response = sendGet(path, apiKey);
        ensureSuccess(response, "GET /bills");
        JsonNode root = parseJson(response.body(), "GET /bills");
        JsonNode results = root.path("results");
        List<PluggyBillPayload> bills = new ArrayList<>();
        if (results.isArray()) {
            for (JsonNode node : results) {
                bills.add(new PluggyBillPayload(
                        textOrNull(node, "id"),
                        localDateOrNull(node, "dueDate"),
                        localDateOrNull(node, "closeDate"),
                        decimalOrNull(node, "totalAmount"),
                        textOrNull(node, "status")
                ));
            }
        }
        return bills;
    }

    @Override
    public List<PluggyTransactionPayload> listBillTransactions(String apiKey, String externalBillId) {
        String path = "/bills/" + urlEncode(externalBillId) + "/transactions";
        HttpResponse<String> response = sendGet(path, apiKey);
        ensureSuccess(response, "GET /bills/{id}/transactions");
        JsonNode root = parseJson(response.body(), "GET /bills/{id}/transactions");
        return parseTransactionsArray(root.path("results"));
    }

    @Override
    public List<PluggyCategoryPayload> listCategories(String apiKey) {
        HttpResponse<String> response = sendGet("/categories", apiKey);
        ensureSuccess(response, "GET /categories");
        JsonNode root = parseJson(response.body(), "GET /categories");
        JsonNode results = root.path("results");
        List<PluggyCategoryPayload> categories = new ArrayList<>();
        if (results.isArray()) {
            for (JsonNode node : results) {
                categories.add(new PluggyCategoryPayload(
                        textOrNull(node, "id"),
                        textOrNull(node, "description"),
                        textOrNull(node, "descriptionTranslated"),
                        textOrNull(node, "parentId")
                ));
            }
        }
        return categories;
    }

    private PluggyItemPayload parseItem(JsonNode root) {
        JsonNode connector = root.path("connector");
        JsonNode error = root.path("error");
        Integer connectorId = connector.hasNonNull("id") ? connector.path("id").asInt() : null;
        String connectorName = textOrNull(connector, "name");
        String errorMessage = textOrNull(error, "message");
        return new PluggyItemPayload(
                textOrNull(root, "id"),
                connectorId,
                connectorName,
                textOrNull(root, "status"),
                textOrNull(root, "executionStatus"),
                errorMessage
        );
    }

    private List<PluggyTransactionPayload> parseTransactionsArray(JsonNode results) {
        List<PluggyTransactionPayload> transactions = new ArrayList<>();
        if (!results.isArray()) {
            return transactions;
        }
        for (JsonNode node : results) {
            JsonNode merchant = node.path("merchant");
            JsonNode ccMeta = node.path("creditCardMetadata");
            String description = textOrNull(node, "description");
            if (description == null || description.isBlank()) {
                description = textOrNull(node, "descriptionRaw");
            }
            Integer installmentNumber = ccMeta.hasNonNull("installmentNumber") ? ccMeta.path("installmentNumber").asInt() : null;
            Integer totalInstallments = ccMeta.hasNonNull("totalInstallments") ? ccMeta.path("totalInstallments").asInt() : null;
            transactions.add(new PluggyTransactionPayload(
                    textOrNull(node, "id"),
                    description,
                    textOrNull(merchant, "name"),
                    decimalOrNull(node, "amount"),
                    textOrNull(node, "type"),
                    textOrNull(node, "status"),
                    localDateOrNull(node, "date"),
                    textOrNull(node, "categoryId"),
                    textOrNull(node, "category"),
                    textOrNull(ccMeta, "billId"),
                    installmentNumber,
                    totalInstallments
            ));
        }
        return transactions;
    }

    private String extractNextCursor(String nextValue) {
        if (nextValue == null || nextValue.isBlank()) {
            return null;
        }
        String trimmed = nextValue.trim();
        int queryIdx = trimmed.indexOf('?');
        if (queryIdx < 0) {
            return trimmed;
        }
        String query = trimmed.substring(queryIdx + 1);
        for (String param : query.split("&")) {
            int eq = param.indexOf('=');
            if (eq > 0 && "after".equals(param.substring(0, eq))) {
                return URLDecoder.decode(param.substring(eq + 1), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private HttpResponse<String> sendGet(String path, String apiKey) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(buildUri(path))
                .timeout(Duration.ofSeconds(Math.max(1, config.httpTimeoutSeconds())))
                .header("Accept", "application/json")
                .GET();
        if (apiKey != null && !apiKey.isBlank()) {
            builder.header("X-API-KEY", apiKey);
        }
        return execute(builder.build(), "GET " + sanitizePath(path));
    }

    private HttpResponse<String> sendJson(String method, String path, String apiKey, Object body) {
        try {
            String json = objectMapper.writeValueAsString(body);
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(buildUri(path))
                    .timeout(Duration.ofSeconds(Math.max(1, config.httpTimeoutSeconds())))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
            if (apiKey != null && !apiKey.isBlank()) {
                builder.header("X-API-KEY", apiKey);
            }
            return execute(builder.build(), method + " " + sanitizePath(path));
        } catch (IOException ex) {
            throw new PluggyGatewayException(502, "Failed to serialize Pluggy request payload.", ex);
        }
    }

    private HttpResponse<String> execute(HttpRequest request, String operation) {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException ex) {
            LOG.warnf("Pluggy request timed out during %s", operation);
            throw new PluggyGatewayException(504, "Tempo limite excedido ao comunicar com a Pluggy API.", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PluggyGatewayException(502, "Comunicação com a Pluggy API foi interrompida.", ex);
        } catch (IOException ex) {
            LOG.warnf("Pluggy I/O failure during %s: %s", operation, ex.getMessage());
            throw new PluggyGatewayException(502, "Falha de comunicação com a Pluggy API.", ex);
        }
    }

    private void ensureSuccess(HttpResponse<String> response, String operation) {
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return;
        }
        if (status == 401) {
            throw new PluggyGatewayException(401, "Pluggy API key expired or unauthorized during " + operation + ".");
        }
        if (status == 403) {
            String detail = extractPluggyErrorMessage(response.body());
            LOG.warnf("Pluggy API returned HTTP 403 during %s%s", operation, detail != null ? ": " + detail : "");
            throw new PluggyGatewayException(403, detail != null
                    ? "Acesso negado pela Pluggy API em " + operation + ": " + detail
                    : "Acesso negado pela Pluggy API em " + operation + ".");
        }
        if (status == 404) {
            throw new ResourceNotFoundException("Recurso não encontrado na Pluggy API (" + operation + ").");
        }
        if (status == 429) {
            Integer retryAfter = response.headers().firstValue("Retry-After")
                    .map(String::trim)
                    .map(val -> {
                        try {
                            return Integer.parseInt(val);
                        } catch (NumberFormatException ignored) {
                            return null;
                        }
                    })
                    .orElse(null);
            throw new PluggyGatewayException(429, "Limite de requisições da Pluggy atingido. Tente novamente em instantes.", retryAfter);
        }
        String errorDetail = extractPluggyErrorMessage(response.body());
        if (errorDetail != null) {
            LOG.warnf("Pluggy API returned HTTP %d during %s: %s", status, operation, errorDetail);
            throw new PluggyGatewayException(502, "Erro na Pluggy API (HTTP " + status + ") durante " + operation + ": " + errorDetail);
        }
        LOG.warnf("Pluggy API returned HTTP %d during %s", status, operation);
        throw new PluggyGatewayException(502, "Erro na Pluggy API (HTTP " + status + ") durante " + operation + ".");
    }

    private String extractPluggyErrorMessage(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            String message = textOrNull(root, "message");
            String codeDescription = textOrNull(root, "codeDescription");
            if (message != null && codeDescription != null && !message.equals(codeDescription)) {
                return message + " (" + codeDescription + ")";
            }
            return message != null ? message : codeDescription;
        } catch (IOException ignored) {
            return null;
        }
    }

    private JsonNode parseJson(String body, String operation) {
        try {
            return objectMapper.readTree(body == null || body.isBlank() ? "{}" : body);
        } catch (IOException ex) {
            throw new PluggyGatewayException(502, "Resposta JSON inválida da Pluggy API em " + operation + ".", ex);
        }
    }

    private URI buildUri(String path) {
        String base = config.baseUrl().endsWith("/")
                ? config.baseUrl().substring(0, config.baseUrl().length() - 1)
                : config.baseUrl();
        return URI.create(base + path);
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String sanitizePath(String path) {
        int q = path.indexOf('?');
        return q >= 0 ? path.substring(0, q) : path;
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || !node.hasNonNull(field)) {
            return null;
        }
        String text = node.path(field).asText();
        return text == null || text.isBlank() ? null : text;
    }

    private static BigDecimal decimalOrNull(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || !node.hasNonNull(field)) {
            return null;
        }
        return node.path(field).decimalValue();
    }

    private static LocalDate localDateOrNull(JsonNode node, String field) {
        String raw = textOrNull(node, field);
        if (raw == null) {
            return null;
        }
        try {
            if (raw.length() == 10) {
                return LocalDate.parse(raw);
            }
            return OffsetDateTime.parse(raw).toLocalDate();
        } catch (Exception ignored) {
            try {
                return Instant.parse(raw).atOffset(ZoneOffset.UTC).toLocalDate();
            } catch (Exception ignoredAgain) {
                return null;
            }
        }
    }
}
