package io.github.tiaggofg.lumo.application.openfinance;

import io.github.tiaggofg.lumo.domain.openfinance.PluggyConnection;
import io.github.tiaggofg.lumo.domain.openfinance.PluggyGatewayException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

@ApplicationScoped
public class PluggyApiKeyCacheService {

    static final Duration PREVENTIVE_RENEWAL_TTL = Duration.ofMinutes(105);

    private record CachedKey(String apiKey, Instant obtainedAt) {
        boolean isFresh(Instant now) {
            return now.isBefore(obtainedAt.plus(PREVENTIVE_RENEWAL_TTL));
        }
    }

    private final PluggyClientPort pluggyClient;
    private final SecretCipherPort secretCipher;
    private final Clock clock;
    private final ConcurrentHashMap<UUID, CachedKey> cache = new ConcurrentHashMap<>();

    @Inject
    public PluggyApiKeyCacheService(
            PluggyClientPort pluggyClient,
            SecretCipherPort secretCipher,
            Clock clock
    ) {
        this.pluggyClient = Objects.requireNonNull(pluggyClient, "pluggyClient must not be null");
        this.secretCipher = Objects.requireNonNull(secretCipher, "secretCipher must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public String getApiKey(PluggyConnection connection) {
        Instant now = clock.instant();
        CachedKey existing = cache.get(connection.getId());
        if (existing != null && existing.isFresh(now)) {
            return existing.apiKey();
        }
        return refreshApiKey(connection, now);
    }

    public <T> T executeWithApiKey(PluggyConnection connection, Function<String, T> action) {
        String apiKey = getApiKey(connection);
        try {
            return action.apply(apiKey);
        } catch (PluggyGatewayException ex) {
            if (ex.getHttpStatus() == 401) {
                invalidate(connection.getId());
                String renewedKey = refreshApiKey(connection, clock.instant());
                return action.apply(renewedKey);
            }
            throw ex;
        }
    }

    public void put(UUID connectionId, String apiKey) {
        if (connectionId != null && apiKey != null && !apiKey.isBlank()) {
            cache.put(connectionId, new CachedKey(apiKey, clock.instant()));
        }
    }

    public void invalidate(UUID connectionId) {
        if (connectionId != null) {
            cache.remove(connectionId);
        }
    }

    private String refreshApiKey(PluggyConnection connection, Instant now) {
        String plaintextSecret = secretCipher.decrypt(connection.getEncryptedClientSecret());
        String apiKey = pluggyClient.authenticate(connection.getClientId(), plaintextSecret);
        cache.put(connection.getId(), new CachedKey(apiKey, now));
        return apiKey;
    }
}
