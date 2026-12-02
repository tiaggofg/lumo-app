package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.Optional;

@ConfigMapping(prefix = "lumo.open-finance")
public interface OpenFinanceConfig {

    @WithDefault("https://api.pluggy.ai")
    String baseUrl();

    Optional<String> encryptionKey();

    @WithDefault("15")
    int httpTimeoutSeconds();

    @WithDefault("90")
    int initialSyncDays();

    @WithDefault("7")
    int incrementalOverlapDays();

    @WithDefault("5")
    int remoteRefreshCooldownMinutes();

    @WithDefault("20")
    int maxTransactionPages();

    @WithDefault("300")
    int webhookToleranceSeconds();

    Optional<String> publicBaseUrl();
}
