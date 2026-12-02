package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.InvalidWebhookSignatureException;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEvent;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEventRepository;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

@Command
public class ProcessPluggyWebhookUseCase {

    private final PluggyConnectionRepository connectionRepository;
    private final BankItemRepository bankItemRepository;
    private final BankTransactionRepository bankTransactionRepository;
    private final PluggyWebhookEventRepository webhookEventRepository;
    private final SecretCipherPort secretCipher;
    private final WebhookSignatureVerifierPort signatureVerifier;
    private final AsyncSyncDispatcherPort asyncSyncDispatcher;
    private final Clock clock;

    @Inject
    public ProcessPluggyWebhookUseCase(
            PluggyConnectionRepository connectionRepository,
            BankItemRepository bankItemRepository,
            BankTransactionRepository bankTransactionRepository,
            PluggyWebhookEventRepository webhookEventRepository,
            SecretCipherPort secretCipher,
            WebhookSignatureVerifierPort signatureVerifier,
            AsyncSyncDispatcherPort asyncSyncDispatcher,
            Clock clock
    ) {
        this.connectionRepository = Objects.requireNonNull(connectionRepository);
        this.bankItemRepository = Objects.requireNonNull(bankItemRepository);
        this.bankTransactionRepository = Objects.requireNonNull(bankTransactionRepository);
        this.webhookEventRepository = Objects.requireNonNull(webhookEventRepository);
        this.secretCipher = Objects.requireNonNull(secretCipher);
        this.signatureVerifier = Objects.requireNonNull(signatureVerifier);
        this.asyncSyncDispatcher = Objects.requireNonNull(asyncSyncDispatcher);
        this.clock = Objects.requireNonNull(clock);
    }

    public WebhookProcessResult process(
            UUID connectionId,
            String signatureHeader,
            byte[] rawBody,
            Function<byte[], WebhookPayload> payloadParser
    ) {
        PluggyConnection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> new InvalidWebhookSignatureException("Unknown Pluggy webhook connection."));

        if (!connection.hasWebhookSecret()) {
            throw new InvalidWebhookSignatureException("Webhook secret is not configured for this connection.");
        }

        Instant now = clock.instant();
        String webhookSecret = secretCipher.decrypt(connection.getEncryptedWebhookSecret());
        signatureVerifier.verify(signatureHeader, rawBody, webhookSecret, now);

        WebhookPayload payload = payloadParser.apply(rawBody);
        String eventType = payload.event() != null ? payload.event().trim() : "unknown";
        String eventId = payload.eventId();

        if (eventId != null && !eventId.isBlank()) {
            if (webhookEventRepository.existsByConnectionIdAndEventId(connectionId, eventId.trim())) {
                return new WebhookProcessResult(true, "duplicate_ignored");
            }
            webhookEventRepository.save(PluggyWebhookEvent.create(
                    connectionId, eventId.trim(), eventType, payload.itemId(), now
            ));
        }

        if ("item/error".equalsIgnoreCase(eventType)) {
            if (payload.itemId() != null && !payload.itemId().isBlank()) {
                Optional<BankItem> itemOpt = bankItemRepository.findByPluggyConnectionIdAndExternalItemId(
                        connectionId, payload.itemId().trim()
                );
                itemOpt.ifPresent(item -> {
                    BankItemExecutionStatus status = payload.errorCode() != null
                            ? BankItemExecutionStatus.fromPluggy(payload.errorCode())
                            : BankItemExecutionStatus.ERROR;
                    item.updateExecutionStatus(status, payload.errorMessage(), now);
                    bankItemRepository.save(item);
                });
            }
            return new WebhookProcessResult(false, "item_error_recorded");
        }

        if ("transactions/deleted".equalsIgnoreCase(eventType)) {
            if (payload.transactionIds() != null && !payload.transactionIds().isEmpty()) {
                List<BankTransaction> affected = bankTransactionRepository
                        .findByConnectionIdAndExternalTransactionIds(connectionId, payload.transactionIds());
                for (BankTransaction tx : affected) {
                    tx.markDeletedAtProvider(now);
                    bankTransactionRepository.save(tx);
                }
            }
            if (payload.itemId() != null && !payload.itemId().isBlank()) {
                asyncSyncDispatcher.dispatchItemSync(connectionId, payload.itemId().trim());
            }
            return new WebhookProcessResult(false, "transactions_deleted_processed");
        }

        if (isSyncTriggerEvent(eventType) && payload.itemId() != null && !payload.itemId().isBlank()) {
            asyncSyncDispatcher.dispatchItemSync(connectionId, payload.itemId().trim());
            return new WebhookProcessResult(false, "sync_dispatched");
        }

        return new WebhookProcessResult(false, "ignored_event_type");
    }

    private static boolean isSyncTriggerEvent(String eventType) {
        return "item/created".equalsIgnoreCase(eventType)
                || "item/updated".equalsIgnoreCase(eventType)
                || "transactions/created".equalsIgnoreCase(eventType)
                || "transactions/updated".equalsIgnoreCase(eventType);
    }

    public record WebhookPayload(
            String event,
            String eventId,
            String itemId,
            List<String> transactionIds,
            String errorCode,
            String errorMessage
    ) {
    }

    public record WebhookProcessResult(
            boolean duplicate,
            String outcome
    ) {
    }
}
