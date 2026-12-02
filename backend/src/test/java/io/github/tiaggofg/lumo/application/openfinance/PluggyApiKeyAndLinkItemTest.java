package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PluggyApiKeyAndLinkItemTest {

    private static final Instant T0 = Instant.parse("2026-12-01T12:00:00Z");

    private PluggyClientPort pluggyClient;
    private SecretCipherPort secretCipher;
    private AtomicReference<Instant> currentInstant;
    private PluggyApiKeyCacheService cacheService;
    private PluggyConnectionRepository connectionRepository;
    private BankItemRepository bankItemRepository;
    private SyncBankItemUseCase syncBankItemUseCase;
    private LinkBankItemUseCase linkBankItemUseCase;

    @BeforeEach
    void setUp() {
        pluggyClient = mock(PluggyClientPort.class);
        secretCipher = mock(SecretCipherPort.class);
        when(secretCipher.decrypt(any())).thenReturn("plain-secret");
        currentInstant = new AtomicReference<>(T0);
        Clock mutableClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return currentInstant.get(); }
        };
        cacheService = new PluggyApiKeyCacheService(pluggyClient, secretCipher, mutableClock);
        connectionRepository = mock(PluggyConnectionRepository.class);
        bankItemRepository = mock(BankItemRepository.class);
        syncBankItemUseCase = mock(SyncBankItemUseCase.class);
        when(bankItemRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        linkBankItemUseCase = new LinkBankItemUseCase(
                connectionRepository, bankItemRepository, pluggyClient, cacheService, syncBankItemUseCase, mutableClock
        );
    }

    @Test
    void shouldReuseCachedApiKeyWithin105Minutes() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "enc", null, null, T0);
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("key-1");

        assertThat(cacheService.getApiKey(conn)).isEqualTo("key-1");
        currentInstant.set(T0.plusSeconds(104 * 60));
        assertThat(cacheService.getApiKey(conn)).isEqualTo("key-1");

        verify(pluggyClient, times(1)).authenticate(conn.getClientId(), "plain-secret");
    }

    @Test
    void shouldPreventivelyRenewApiKeyAt105Minutes() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "enc", null, null, T0);
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("key-1", "key-2");

        assertThat(cacheService.getApiKey(conn)).isEqualTo("key-1");
        currentInstant.set(T0.plusSeconds(105 * 60));
        assertThat(cacheService.getApiKey(conn)).isEqualTo("key-2");

        verify(pluggyClient, times(2)).authenticate(conn.getClientId(), "plain-secret");
    }

    @Test
    void shouldRetryOnceWithFreshApiKeyOn401() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "enc", null, null, T0);
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("expired-key", "fresh-key");

        String result = cacheService.executeWithApiKey(conn, key -> {
            if ("expired-key".equals(key)) {
                throw new PluggyGatewayException(401, "expired");
            }
            return "ok-" + key;
        });

        assertThat(result).isEqualTo("ok-fresh-key");
        verify(pluggyClient, times(2)).authenticate(conn.getClientId(), "plain-secret");
    }

    @Test
    void shouldNotRetryOnNon401GatewayError() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "enc", null, null, T0);
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("key-1");

        assertThatThrownBy(() -> cacheService.executeWithApiKey(conn, k -> {
            throw new PluggyGatewayException(429, "rate limit");
        })).isInstanceOf(PluggyGatewayException.class);
        verify(pluggyClient, times(1)).authenticate(conn.getClientId(), "plain-secret");
    }

    @Test
    void shouldLinkBankItemViaGetItemAndTriggerInitialSync() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "enc", null, null, T0);
        String extItemId = UUID.randomUUID().toString();
        when(connectionRepository.findById(conn.getId())).thenReturn(Optional.of(conn));
        when(bankItemRepository.findByPluggyConnectionIdAndExternalItemId(conn.getId(), extItemId)).thenReturn(Optional.empty());
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("k1");
        when(pluggyClient.getItem("k1", extItemId)).thenReturn(new PluggyClientPort.PluggyItemPayload(
                extItemId, 201, "Nubank", "UPDATED", "SUCCESS", null
        ));
        when(syncBankItemUseCase.syncItem(any(), eq(false))).thenReturn(
                new SyncBankItemUseCase.SyncSummary(UUID.randomUUID(), "Nubank", false, 2, 5, 0, 1, T0)
        );

        var result = linkBankItemUseCase.link(conn.getId(), extItemId);

        assertThat(result.item().connectorName()).isEqualTo("Nubank");
        assertThat(result.initialSync().accountsSynced()).isEqualTo(2);
        verify(pluggyClient).getItem("k1", extItemId);
    }

    @Test
    void shouldRejectInvalidUuidItemIdWith400() {
        assertThatThrownBy(() -> linkBankItemUseCase.link(UUID.randomUUID(), "not-a-uuid"))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void shouldRejectDuplicateItemIdInSameConnectionWith409() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "enc", null, null, T0);
        String extItemId = UUID.randomUUID().toString();
        when(connectionRepository.findById(conn.getId())).thenReturn(Optional.of(conn));
        when(bankItemRepository.findByPluggyConnectionIdAndExternalItemId(conn.getId(), extItemId))
                .thenReturn(Optional.of(BankItem.create(conn.getId(), extItemId, 201, "Nubank", BankItemExecutionStatus.UPDATED, T0)));

        assertThatThrownBy(() -> linkBankItemUseCase.link(conn.getId(), extItemId))
                .isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void shouldUnlinkExistingBankItemAndThrow404WhenMissing() {
        UUID itemId = UUID.randomUUID();
        BankItem item = BankItem.create(UUID.randomUUID(), UUID.randomUUID().toString(), 201, "Inter", BankItemExecutionStatus.UPDATED, T0);
        when(bankItemRepository.findById(itemId)).thenReturn(Optional.of(item));

        linkBankItemUseCase.unlink(itemId);
        verify(bankItemRepository).deleteById(itemId);

        UUID missing = UUID.randomUUID();
        when(bankItemRepository.findById(missing)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> linkBankItemUseCase.unlink(missing)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldInvalidateCachedApiKeyExplicitly() {
        PluggyConnection conn = PluggyConnection.create("C", UUID.randomUUID(), "enc", null, null, T0);
        cacheService.put(conn.getId(), "k-old");
        cacheService.invalidate(conn.getId());
        when(pluggyClient.authenticate(conn.getClientId(), "plain-secret")).thenReturn("k-new");

        assertThat(cacheService.getApiKey(conn)).isEqualTo("k-new");
    }
}
