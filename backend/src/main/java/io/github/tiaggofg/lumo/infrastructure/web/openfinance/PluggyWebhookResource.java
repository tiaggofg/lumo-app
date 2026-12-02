package io.github.tiaggofg.lumo.infrastructure.web.openfinance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.tiaggofg.lumo.application.openfinance.ProcessPluggyWebhookUseCase;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Path("/api/v1/open-finance/webhooks/pluggy")
@Produces(MediaType.APPLICATION_JSON)
public class PluggyWebhookResource {

    private static final Logger LOG = Logger.getLogger(PluggyWebhookResource.class);

    private final ProcessPluggyWebhookUseCase processWebhookUseCase;
    private final ObjectMapper objectMapper;

    @Inject
    public PluggyWebhookResource(
            ProcessPluggyWebhookUseCase processWebhookUseCase,
            ObjectMapper objectMapper
    ) {
        this.processWebhookUseCase = processWebhookUseCase;
        this.objectMapper = objectMapper;
    }

    @POST
    @Path("/{connectionId}")
    @Consumes(MediaType.WILDCARD)
    public ProcessPluggyWebhookUseCase.WebhookProcessResult receive(
            @PathParam("connectionId") UUID connectionId,
            @HeaderParam("X-Pluggy-Signature") String signatureHeader,
            byte[] rawBody
    ) {
        try {
            return processWebhookUseCase.process(connectionId, signatureHeader, rawBody, this::parsePayload);
        } catch (RuntimeException ex) {
            LOG.warnf("Pluggy webhook rejected for connection=%s: %s", connectionId, ex.getMessage());
            throw ex;
        }
    }

    private ProcessPluggyWebhookUseCase.WebhookPayload parsePayload(byte[] rawBody) {
        try {
            JsonNode root = objectMapper.readTree(rawBody == null || rawBody.length == 0 ? "{}".getBytes() : rawBody);
            String event = textOrNull(root, "event");
            String eventId = textOrNull(root, "eventId");
            if (eventId == null) {
                eventId = textOrNull(root, "id");
            }
            String itemId = textOrNull(root, "itemId");
            if (itemId == null && root.has("data")) {
                itemId = textOrNull(root.path("data"), "itemId");
            }
            List<String> txIds = new ArrayList<>();
            extractStringArray(root.path("transactionIds"), txIds);
            if (txIds.isEmpty() && root.has("data")) {
                extractStringArray(root.path("data").path("transactionIds"), txIds);
            }
            JsonNode errorNode = root.path("error");
            String errorCode = textOrNull(errorNode, "code");
            String errorMessage = textOrNull(errorNode, "message");
            return new ProcessPluggyWebhookUseCase.WebhookPayload(event, eventId, itemId, txIds, errorCode, errorMessage);
        } catch (IOException ex) {
            throw new DomainValidationException("body", "Invalid JSON payload in Pluggy webhook.");
        }
    }

    private static void extractStringArray(JsonNode arrayNode, List<String> target) {
        if (arrayNode != null && arrayNode.isArray()) {
            for (JsonNode n : arrayNode) {
                if (n.isTextual() && !n.asText().isBlank()) {
                    target.add(n.asText().trim());
                }
            }
        }
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || node.isMissingNode() || !node.hasNonNull(field)) {
            return null;
        }
        String text = node.path(field).asText();
        return text == null || text.isBlank() ? null : text.trim();
    }
}
