package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.catalog.Beneficiary;
import io.github.tiaggofg.lumo.domain.catalog.BeneficiaryRepository;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemExecutionStatus;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.OpenFinanceUnavailableException;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceConflictException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManagePluggyConnectionUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private PluggyConnectionRepository connectionRepository;
    private BankItemRepository bankItemRepository;
    private BeneficiaryRepository beneficiaryRepository;
    private PluggyClientPort pluggyClient;
    private SecretCipherPort secretCipher;
    private PluggyApiKeyCacheService apiKeyCache;
    private OpenFinanceSettingsPort settings;
    private ManagePluggyConnectionUseCase useCase;
    private CreatePluggyConnectTokenUseCase connectTokenUseCase;

    @BeforeEach
    void setUp() {
        connectionRepository = mock(PluggyConnectionRepository.class);
        bankItemRepository = mock(BankItemRepository.class);
        beneficiaryRepository = mock(BeneficiaryRepository.class);
        pluggyClient = mock(PluggyClientPort.class);
        secretCipher = mock(SecretCipherPort.class);
        settings = mock(OpenFinanceSettingsPort.class);
        when(secretCipher.isConfigured()).thenReturn(true);
        when(secretCipher.encrypt(any())).thenAnswer(inv -> "v1:enc:" + inv.getArgument(0));
        when(secretCipher.decrypt(any())).thenAnswer(inv -> ((String) inv.getArgument(0)).replace("v1:enc:", ""));
        when(settings.publicBaseUrl()).thenReturn(Optional.of("https://api.lumo.app"));
        when(bankItemRepository.findByPluggyConnectionId(any())).thenReturn(List.of());
        when(connectionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        apiKeyCache = new PluggyApiKeyCacheService(pluggyClient, secretCipher, CLOCK);
        useCase = new ManagePluggyConnectionUseCase(
                connectionRepository, bankItemRepository, beneficiaryRepository,
                pluggyClient, secretCipher, apiKeyCache, settings, CLOCK
        );
        connectTokenUseCase = new CreatePluggyConnectTokenUseCase(
                connectionRepository, bankItemRepository, pluggyClient, apiKeyCache, secretCipher
        );
    }

    @Test
    void shouldCreateConnectionValidatingWithPluggyAuthAndEncryptingSecrets() {
        UUID clientId = UUID.randomUUID();
        UUID benId = UUID.randomUUID();
        when(beneficiaryRepository.findById(benId)).thenReturn(Optional.of(Beneficiary.create("Tiago", NOW)));
        when(pluggyClient.authenticate(clientId, "plain-secret")).thenReturn("api-key-1");

        var view = useCase.create(new ManagePluggyConnectionUseCase.CreateConnectionCommand(
                "Meu Pluggy", clientId, "plain-secret", "wh-secret", benId
        ));

        assertThat(view.label()).isEqualTo("Meu Pluggy");
        assertThat(view.hasClientSecret()).isTrue();
        assertThat(view.hasWebhookSecret()).isTrue();
        assertThat(view.webhookUrl()).isEqualTo("https://api.lumo.app/api/v1/open-finance/webhooks/pluggy/" + view.id());
        verify(secretCipher).encrypt("plain-secret");
        verify(secretCipher).encrypt("wh-secret");
    }

    @Test
    void shouldRejectInvalidPluggyCredentialsWithoutPersisting() {
        UUID clientId = UUID.randomUUID();
        when(pluggyClient.authenticate(clientId, "bad")).thenThrow(new BusinessRuleViolationException("Invalid"));

        assertThatThrownBy(() -> useCase.create(new ManagePluggyConnectionUseCase.CreateConnectionCommand(
                "Bad", clientId, "bad", null, null
        ))).isInstanceOf(BusinessRuleViolationException.class);

        verify(connectionRepository, never()).save(any());
    }

    @Test
    void shouldRejectDuplicateClientIdWith409() {
        UUID clientId = UUID.randomUUID();
        when(connectionRepository.findByClientId(clientId)).thenReturn(Optional.of(
                PluggyConnection.create("Existing", clientId, "v1:enc:s", null, null, NOW)
        ));

        assertThatThrownBy(() -> useCase.create(new ManagePluggyConnectionUseCase.CreateConnectionCommand(
                "Dup", clientId, "sec", null, null
        ))).isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void shouldThrow503WhenEncryptionKeyNotConfigured() {
        when(secretCipher.isConfigured()).thenReturn(false);

        assertThatThrownBy(() -> useCase.create(new ManagePluggyConnectionUseCase.CreateConnectionCommand(
                "Label", UUID.randomUUID(), "sec", null, null
        ))).isInstanceOf(OpenFinanceUnavailableException.class);
    }

    @Test
    void shouldPreserveExistingSecretsWhenUpdatingWithBlankSecretFields() {
        UUID clientId = UUID.randomUUID();
        PluggyConnection existing = PluggyConnection.create("Old", clientId, "v1:enc:orig-sec", "v1:enc:orig-wh", null, NOW);
        when(connectionRepository.findById(existing.getId())).thenReturn(Optional.of(existing));

        var updated = useCase.update(existing.getId(), new ManagePluggyConnectionUseCase.UpdateConnectionCommand(
                "New Label", clientId, "", "", false, null
        ));

        assertThat(updated.label()).isEqualTo("New Label");
        assertThat(updated.hasWebhookSecret()).isTrue();
        assertThat(existing.getEncryptedClientSecret()).isEqualTo("v1:enc:orig-sec");
        assertThat(existing.getEncryptedWebhookSecret()).isEqualTo("v1:enc:orig-wh");
        verify(pluggyClient, never()).authenticate(any(), any());
    }

    @Test
    void shouldReauthenticateWhenUpdatingClientSecret() {
        UUID clientId = UUID.randomUUID();
        PluggyConnection existing = PluggyConnection.create("Old", clientId, "v1:enc:old", null, null, NOW);
        when(connectionRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(pluggyClient.authenticate(clientId, "new-secret")).thenReturn("new-api-key");

        useCase.update(existing.getId(), new ManagePluggyConnectionUseCase.UpdateConnectionCommand(
                "Old", clientId, "new-secret", "new-wh", false, null
        ));

        verify(pluggyClient).authenticate(clientId, "new-secret");
        assertThat(existing.getEncryptedClientSecret()).isEqualTo("v1:enc:new-secret");
        assertThat(existing.getEncryptedWebhookSecret()).isEqualTo("v1:enc:new-wh");
    }

    @Test
    void shouldDeleteConnectionAndInvalidateCache() {
        PluggyConnection existing = PluggyConnection.create("Del", UUID.randomUUID(), "v1:enc:s", null, null, NOW);
        when(connectionRepository.findById(existing.getId())).thenReturn(Optional.of(existing));

        useCase.delete(existing.getId());

        verify(connectionRepository).deleteById(existing.getId());
    }

    @Test
    void shouldThrow404WhenDeletingUnknownConnection() {
        UUID missing = UUID.randomUUID();
        when(connectionRepository.findById(missing)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.delete(missing)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldCreateConnectTokenForNewOrExistingItem() {
        PluggyConnection conn = PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc:sec", null, null, NOW);
        BankItem item = BankItem.create(conn.getId(), "ext-item-1", 201, "Nubank", BankItemExecutionStatus.LOGIN_ERROR, NOW);
        when(connectionRepository.findById(conn.getId())).thenReturn(Optional.of(conn));
        when(bankItemRepository.findById(item.getId())).thenReturn(Optional.of(item));
        when(pluggyClient.authenticate(conn.getClientId(), "sec")).thenReturn("key-1");
        when(pluggyClient.createConnectToken("key-1", null)).thenReturn("ct-new");
        when(pluggyClient.createConnectToken("key-1", "ext-item-1")).thenReturn("ct-update");

        var resNew = connectTokenUseCase.execute(conn.getId(), null);
        assertThat(resNew.accessToken()).isEqualTo("ct-new");
        assertThat(resNew.externalItemId()).isNull();

        var resUpdate = connectTokenUseCase.execute(conn.getId(), item.getId());
        assertThat(resUpdate.accessToken()).isEqualTo("ct-update");
        assertThat(resUpdate.externalItemId()).isEqualTo("ext-item-1");
    }

    @Test
    void shouldRejectConnectTokenWhenItemBelongsToAnotherConnection() {
        PluggyConnection conn = PluggyConnection.create("Conn", UUID.randomUUID(), "v1:enc:sec", null, null, NOW);
        BankItem otherItem = BankItem.create(UUID.randomUUID(), "ext-other", 201, "Inter", BankItemExecutionStatus.OUTDATED, NOW);
        when(connectionRepository.findById(conn.getId())).thenReturn(Optional.of(conn));
        when(bankItemRepository.findById(otherItem.getId())).thenReturn(Optional.of(otherItem));

        assertThatThrownBy(() -> connectTokenUseCase.execute(conn.getId(), otherItem.getId()))
                .isInstanceOf(BusinessRuleViolationException.class);
    }
}
