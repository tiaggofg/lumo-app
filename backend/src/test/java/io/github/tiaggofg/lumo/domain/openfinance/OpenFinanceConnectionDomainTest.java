package io.github.tiaggofg.lumo.domain.openfinance;

import io.github.tiaggofg.lumo.domain.shared.DomainValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenFinanceConnectionDomainTest {

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    @Test
    void shouldCreatePluggyConnectionWithTrimmedLabelAndSecrets() {
        UUID clientId = UUID.randomUUID();
        UUID beneficiaryId = UUID.randomUUID();

        PluggyConnection connection = PluggyConnection.create(
                "  Meu Pluggy Família  ",
                clientId,
                "v1:enc-secret",
                "v1:enc-webhook",
                beneficiaryId,
                NOW
        );

        assertThat(connection.getId()).isNotNull();
        assertThat(connection.getLabel()).isEqualTo("Meu Pluggy Família");
        assertThat(connection.getClientId()).isEqualTo(clientId);
        assertThat(connection.getEncryptedClientSecret()).isEqualTo("v1:enc-secret");
        assertThat(connection.hasWebhookSecret()).isTrue();
        assertThat(connection.getDefaultBeneficiaryId()).isEqualTo(beneficiaryId);
        assertThat(connection.isActive()).isTrue();
    }

    @Test
    void shouldRejectBlankOrTooLongConnectionLabel() {
        UUID clientId = UUID.randomUUID();
        assertThatThrownBy(() -> PluggyConnection.create("   ", clientId, "enc", null, null, NOW))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> PluggyConnection.create("a".repeat(81), clientId, "enc", null, null, NOW))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void shouldRejectNullClientIdOrBlankEncryptedSecret() {
        assertThatThrownBy(() -> PluggyConnection.create("Label", null, "enc", null, null, NOW))
                .isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> PluggyConnection.create("Label", UUID.randomUUID(), "  ", null, null, NOW))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void shouldPreserveExistingSecretsWhenUpdatingWithBlankSecrets() {
        UUID clientId = UUID.randomUUID();
        PluggyConnection connection = PluggyConnection.create("Original", clientId, "v1:secret-1", "v1:wh-1", null, NOW);
        Instant later = NOW.plusSeconds(60);

        connection.update("Atualizado", clientId, null, "", false, UUID.randomUUID(), later);

        assertThat(connection.getLabel()).isEqualTo("Atualizado");
        assertThat(connection.getEncryptedClientSecret()).isEqualTo("v1:secret-1");
        assertThat(connection.getEncryptedWebhookSecret()).isEqualTo("v1:wh-1");
        assertThat(connection.getUpdatedAt()).isEqualTo(later);
    }

    @Test
    void shouldReplaceOrClearWebhookSecretWhenRequested() {
        UUID clientId = UUID.randomUUID();
        PluggyConnection connection = PluggyConnection.create("Original", clientId, "v1:secret-1", "v1:wh-1", null, NOW);

        connection.update("Original", clientId, "v1:secret-2", "v1:wh-2", false, null, NOW.plusSeconds(10));
        assertThat(connection.getEncryptedClientSecret()).isEqualTo("v1:secret-2");
        assertThat(connection.getEncryptedWebhookSecret()).isEqualTo("v1:wh-2");

        connection.update("Original", clientId, null, null, true, null, NOW.plusSeconds(20));
        assertThat(connection.hasWebhookSecret()).isFalse();
        assertThat(connection.getEncryptedWebhookSecret()).isNull();
    }

    @Test
    void shouldEnforceRemoteRefreshCooldownOnBankItem() {
        BankItem item = BankItem.create(UUID.randomUUID(), "item-123", 201, "Nubank", BankItemExecutionStatus.UPDATED, NOW);
        Duration cooldown = Duration.ofMinutes(5);

        assertThat(item.canTriggerRemoteRefresh(NOW, cooldown)).isTrue();

        item.recordRemoteTrigger(NOW);
        assertThat(item.canTriggerRemoteRefresh(NOW.plusSeconds(299), cooldown)).isFalse();
        assertThat(item.canTriggerRemoteRefresh(NOW.plusSeconds(300), cooldown)).isTrue();
    }

    @Test
    void shouldTrackSyncSuccessAndFailureOnBankItem() {
        BankItem item = BankItem.create(UUID.randomUUID(), "item-123", 201, "Nubank", BankItemExecutionStatus.CREATED, NOW);

        item.markSyncFailed(BankItemExecutionStatus.LOGIN_ERROR, "x".repeat(600), NOW.plusSeconds(10));
        assertThat(item.getExecutionStatus()).isEqualTo(BankItemExecutionStatus.LOGIN_ERROR);
        assertThat(item.getExecutionStatus().needsReauthentication()).isTrue();
        assertThat(item.getLastErrorMessage()).hasSize(500);
        assertThat(item.getLastSyncedAt()).isNull();

        item.markSyncSucceeded("Nubank Brasil", 201, BankItemExecutionStatus.UPDATED, NOW.plusSeconds(30));
        assertThat(item.getConnectorName()).isEqualTo("Nubank Brasil");
        assertThat(item.getLastSyncedAt()).isEqualTo(NOW.plusSeconds(30));
        assertThat(item.getLastErrorMessage()).isNull();
    }

    @Test
    void shouldMapPluggyExecutionStatusesSafely() {
        assertThat(BankItemExecutionStatus.fromPluggy("SUCCESS")).isEqualTo(BankItemExecutionStatus.UPDATED);
        assertThat(BankItemExecutionStatus.fromPluggy("WAITING_USER_INPUT").needsReauthentication()).isTrue();
        assertThat(BankItemExecutionStatus.fromPluggy("OUTDATED").needsReauthentication()).isTrue();
        assertThat(BankItemExecutionStatus.fromPluggy("INVALID_CREDENTIALS")).isEqualTo(BankItemExecutionStatus.LOGIN_ERROR);
        assertThat(BankItemExecutionStatus.fromPluggy("UNKNOWN_VALUE")).isEqualTo(BankItemExecutionStatus.ERROR);
    }

    @Test
    void shouldRejectBlankExternalItemId() {
        assertThatThrownBy(() -> BankItem.create(UUID.randomUUID(), " ", 1, "Itaú", BankItemExecutionStatus.CREATED, NOW))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void shouldCreateAndUpdateBankAccountPreservingUserConfigOnSync() {
        UUID beneficiaryId = UUID.randomUUID();
        BankAccount account = BankAccount.create(
                UUID.randomUUID(),
                "acc-1",
                BankAccountType.CREDIT,
                BankAccountSubtype.CREDIT_CARD,
                "Nubank Ultravioleta",
                "1234",
                "brl",
                new BigDecimal("1500.456"),
                new BigDecimal("10000"),
                new BigDecimal("8499.54"),
                LocalDate.of(2026, 12, 5),
                LocalDate.of(2026, 12, 12),
                beneficiaryId,
                NOW
        );

        assertThat(account.isCreditCard()).isTrue();
        assertThat(account.getBalance()).isEqualByComparingTo("1500.46");
        assertThat(account.getCurrencyCode()).isEqualTo("BRL");
        assertThat(account.displayName()).isEqualTo("Nubank Ultravioleta");

        UUID newBeneficiaryId = UUID.randomUUID();
        account.updateConfig("Cartão Família", newBeneficiaryId, false, NOW.plusSeconds(10));
        assertThat(account.displayName()).isEqualTo("Cartão Família");
        assertThat(account.isSyncToInbox()).isFalse();

        account.updateFromSync(
                "Nubank UV",
                "1234",
                "BRL",
                new BigDecimal("2000.00"),
                new BigDecimal("10000.00"),
                new BigDecimal("8000.00"),
                LocalDate.of(2026, 12, 5),
                LocalDate.of(2026, 12, 12),
                NOW.plusSeconds(20)
        );
        assertThat(account.displayName()).isEqualTo("Cartão Família");
        assertThat(account.getDefaultBeneficiaryId()).isEqualTo(newBeneficiaryId);
        assertThat(account.isSyncToInbox()).isFalse();
        assertThat(account.getBalance()).isEqualByComparingTo("2000.00");
    }

    @Test
    void shouldRejectTooLongCustomAccountName() {
        BankAccount account = BankAccount.create(
                UUID.randomUUID(), "acc-2", BankAccountType.BANK, BankAccountSubtype.CHECKING_ACCOUNT,
                "Conta Corrente", null, "BRL", BigDecimal.TEN, null, null, null, null, null, NOW
        );

        assertThatThrownBy(() -> account.updateConfig("a".repeat(81), null, true, NOW))
                .isInstanceOf(DomainValidationException.class);
    }

    @Test
    void shouldExposePluggyGatewayExceptionStatusAndRetryAfter() {
        PluggyGatewayException ex = new PluggyGatewayException(429, "Rate limit exceeded", 60);
        assertThat(ex.getHttpStatus()).isEqualTo(429);
        assertThat(ex.getRetryAfterSeconds()).isEqualTo(60);
        assertThat(ex.getMessage()).isEqualTo("Rate limit exceeded");
    }
}
