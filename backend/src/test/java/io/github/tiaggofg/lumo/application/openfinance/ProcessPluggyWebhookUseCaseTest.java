package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransaction;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionDirection;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankTransactionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InboxStatus;
import io.github.tiaggofg.lumo.domain.openfinance.InvalidWebhookSignatureException;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyWebhookEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProcessPluggyWebhookUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    private PluggyConnectionRepository connectionRepository;
    private BankItemRepository bankItemRepository;
    private BankTransactionRepository bankTransactionRepository;
    private PluggyWebhookEventRepository webhookEventRepository;
    private SecretCipherPort secretCipher;
    private WebhookSignatureVerifierPort signatureVerifier;
    private AsyncSyncDispatcherPort asyncSyncDispatcher;
    private ProcessPluggyWebhookUseCase useCase;
    private PluggyConnection conn;

    @BeforeEach
    void setUp() {
        connectionRepository = mock(PluggyConnectionRepository.class);
        bankItemRepository = mock(BankItemRepository.class);
        bankTransactionRepository = mock(BankTransactionRepository.class);
        webhookEventRepository = mock(PluggyWebhookEventRepository.class);
        secretCipher = mock(SecretCipherPort.class);
        signatureVerifier = mock(WebhookSignatureVerifierPort.class);
        asyncSyncDispatcher = mock(AsyncSyncDispatcherPort.class);

        conn = PluggyConnection.create("Conn", UUID.randomUUID(), "v1:sec", "v1:whsec", null, NOW);
        when(connectionRepository.findById(conn.getId())).thenReturn(Optional.of(conn));
        when(secretCipher.decrypt("v1:whsec")).thenReturn("whsec_plain");

        useCase = new ProcessPluggyWebhookUseCase(
                connectionRepository, bankItemRepository, bankTransactionRepository,
                webhookEventRepository, secretCipher, signatureVerifier, asyncSyncDispatcher,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldRejectUnknownConnectionWith401() {
        UUID unknown = UUID.randomUUID();
        when(connectionRepository.findById(unknown)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> useCase.process(unknown, "sig", new byte[0], b -> null))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void shouldRejectConnectionWithoutConfiguredWebhookSecretWith401() {
        PluggyConnection noSecret = PluggyConnection.create("NoWh", UUID.randomUUID(), "v1:sec", null, null, NOW);
        when(connectionRepository.findById(noSecret.getId())).thenReturn(Optional.of(noSecret));
        assertThatThrownBy(() -> useCase.process(noSecret.getId(), "sig", new byte[0], b -> null))
                .isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void shouldPropagateInvalidSignatureBeforeParsingPayload() {
        doThrow(new InvalidWebhookSignatureException("bad")).when(signatureVerifier).verify(any(), any(), any(), any());
        assertThatThrownBy(() -> useCase.process(conn.getId(), "bad", "{}".getBytes(StandardCharsets.UTF_8), b -> {
            throw new AssertionError("Should not parse payload on invalid signature");
        })).isInstanceOf(InvalidWebhookSignatureException.class);
    }

    @Test
    void shouldIgnoreDuplicateEventIdIdempotently() {
        when(webhookEventRepository.existsByConnectionIdAndEventId(conn.getId(), "evt-dup")).thenReturn(true);

        var res = useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("item/updated", "evt-dup", "item-1", List.of(), null, null));

        assertThat(res.duplicate()).isTrue();
        verify(asyncSyncDispatcher, never()).dispatchItemSync(any(), any());
    }

    @Test
    void shouldDispatchAsyncSyncForItemUpdatedEvent() {
        var res = useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("item/updated", "evt-1", "item-1", List.of(), null, null));

        assertThat(res.duplicate()).isFalse();
        assertThat(res.outcome()).isEqualTo("sync_dispatched");
        verify(webhookEventRepository).save(any());
        verify(asyncSyncDispatcher).dispatchItemSync(conn.getId(), "item-1");
    }

    @Test
    void shouldDispatchAsyncSyncForTransactionsCreatedAndUpdated() {
        useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("transactions/created", "evt-2", "item-2", List.of(), null, null));
        useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("transactions/updated", "evt-3", "item-2", List.of(), null, null));

        verify(asyncSyncDispatcher, org.mockito.Mockito.times(2)).dispatchItemSync(conn.getId(), "item-2");
    }

    @Test
    void shouldRecordErrorStatusOnItemErrorWebhook() {
        BankItem item = BankItem.create(conn.getId(), "item-err", 201, "Nubank", BankItemExecutionStatus.UPDATED, NOW);
        when(bankItemRepository.findByPluggyConnectionIdAndExternalItemId(conn.getId(), "item-err"))
                .thenReturn(Optional.of(item));

        var res = useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("item/error", "evt-err", "item-err", List.of(), "LOGIN_ERROR", "Senha expirada"));

        assertThat(res.outcome()).isEqualTo("item_error_recorded");
        assertThat(item.getExecutionStatus()).isEqualTo(BankItemExecutionStatus.LOGIN_ERROR);
        assertThat(item.getLastErrorMessage()).isEqualTo("Senha expirada");
        verify(bankItemRepository).save(item);
        verify(asyncSyncDispatcher, never()).dispatchItemSync(any(), any());
    }

    @Test
    void shouldMarkDeletedTransactionsPreservingImportedOnes() {
        BankTransaction pending = BankTransaction.create(
                UUID.randomUUID(), null, "ext-1", BankTransactionDirection.DEBIT, BankTransactionStatus.PENDING,
                LocalDate.of(2026, 12, 1), "Pendente", null, new BigDecimal("50.00"), null, null, null, null, false, true, NOW
        );
        BankTransaction imported = BankTransaction.create(
                UUID.randomUUID(), null, "ext-2", BankTransactionDirection.DEBIT, BankTransactionStatus.POSTED,
                LocalDate.of(2026, 12, 1), "Importada", null, new BigDecimal("90.00"), null, null, null, null, false, true, NOW
        );
        imported.markImported(UUID.randomUUID(), NOW);

        when(bankTransactionRepository.findByConnectionIdAndExternalTransactionIds(conn.getId(), List.of("ext-1", "ext-2")))
                .thenReturn(List.of(pending, imported));

        var res = useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("transactions/deleted", "evt-del", "item-1", List.of("ext-1", "ext-2"), null, null));

        assertThat(res.outcome()).isEqualTo("transactions_deleted_processed");
        assertThat(pending.isDeletedAtProvider()).isTrue();
        assertThat(pending.getInboxStatus()).isEqualTo(InboxStatus.NOT_ELIGIBLE);
        assertThat(imported.isDeletedAtProvider()).isTrue();
        assertThat(imported.getInboxStatus()).isEqualTo(InboxStatus.IMPORTED);
        verify(asyncSyncDispatcher).dispatchItemSync(conn.getId(), "item-1");
    }

    @Test
    void shouldHandleEventWithoutEventIdGracefully() {
        var res = useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("item/created", null, "item-new", List.of(), null, null));

        assertThat(res.outcome()).isEqualTo("sync_dispatched");
        verify(webhookEventRepository, never()).save(any());
        verify(asyncSyncDispatcher).dispatchItemSync(conn.getId(), "item-new");
    }

    @Test
    void shouldIgnoreUnrecognizedEventTypesSafely() {
        var res = useCase.process(conn.getId(), "valid", "{}".getBytes(StandardCharsets.UTF_8),
                b -> new ProcessPluggyWebhookUseCase.WebhookPayload("connector/status_updated", "evt-x", null, List.of(), null, null));

        assertThat(res.outcome()).isEqualTo("ignored_event_type");
        verify(asyncSyncDispatcher, never()).dispatchItemSync(any(), any());
    }
}
