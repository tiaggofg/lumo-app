package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.application.stereotype.Command;
import io.github.tiaggofg.lumo.domain.openfinance.BankItem;
import io.github.tiaggofg.lumo.domain.openfinance.BankItemRepository;
import io.github.tiaggofg.lumo.domain.openfinance.OpenFinanceUnavailableException;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnectionRepository;
import io.github.tiaggofg.lumo.domain.shared.BusinessRuleViolationException;
import io.github.tiaggofg.lumo.domain.shared.ResourceNotFoundException;
import jakarta.inject.Inject;

import java.util.Objects;
import java.util.UUID;

@Command
public class CreatePluggyConnectTokenUseCase {

    private final PluggyConnectionRepository connectionRepository;
    private final BankItemRepository bankItemRepository;
    private final PluggyClientPort pluggyClient;
    private final PluggyApiKeyCacheService apiKeyCache;
    private final SecretCipherPort secretCipher;

    @Inject
    public CreatePluggyConnectTokenUseCase(
            PluggyConnectionRepository connectionRepository,
            BankItemRepository bankItemRepository,
            PluggyClientPort pluggyClient,
            PluggyApiKeyCacheService apiKeyCache,
            SecretCipherPort secretCipher
    ) {
        this.connectionRepository = Objects.requireNonNull(connectionRepository);
        this.bankItemRepository = Objects.requireNonNull(bankItemRepository);
        this.pluggyClient = Objects.requireNonNull(pluggyClient);
        this.apiKeyCache = Objects.requireNonNull(apiKeyCache);
        this.secretCipher = Objects.requireNonNull(secretCipher);
    }

    public ConnectTokenResult execute(UUID connectionId, UUID bankItemIdOrNull) {
        if (!secretCipher.isConfigured()) {
            throw new OpenFinanceUnavailableException("Open Finance encryption key is not configured.");
        }
        PluggyConnection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Pluggy connection not found: " + connectionId));

        String externalItemId = null;
        if (bankItemIdOrNull != null) {
            BankItem item = bankItemRepository.findById(bankItemIdOrNull)
                    .orElseThrow(() -> new ResourceNotFoundException("Bank item not found: " + bankItemIdOrNull));
            if (!item.getPluggyConnectionId().equals(connectionId)) {
                throw new BusinessRuleViolationException("Bank item does not belong to the specified Pluggy connection.");
            }
            externalItemId = item.getExternalItemId();
        }

        final String targetItemId = externalItemId;
        String accessToken = apiKeyCache.executeWithApiKey(
                connection,
                apiKey -> pluggyClient.createConnectToken(apiKey, targetItemId)
        );
        return new ConnectTokenResult(accessToken, targetItemId);
    }

    public record ConnectTokenResult(String accessToken, String externalItemId) {
    }
}
