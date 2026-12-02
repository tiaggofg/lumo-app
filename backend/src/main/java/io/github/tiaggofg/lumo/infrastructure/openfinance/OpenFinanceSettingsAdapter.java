package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.OpenFinanceSettingsPort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.Optional;

@ApplicationScoped
public class OpenFinanceSettingsAdapter implements OpenFinanceSettingsPort {

    private final OpenFinanceConfig config;

    @Inject
    public OpenFinanceSettingsAdapter(OpenFinanceConfig config) {
        this.config = config;
    }

    @Override
    public int initialSyncDays() {
        return config.initialSyncDays();
    }

    @Override
    public int incrementalOverlapDays() {
        return config.incrementalOverlapDays();
    }

    @Override
    public int remoteRefreshCooldownMinutes() {
        return config.remoteRefreshCooldownMinutes();
    }

    @Override
    public int maxTransactionPages() {
        return config.maxTransactionPages();
    }

    @Override
    public Optional<String> publicBaseUrl() {
        return config.publicBaseUrl().map(String::trim).filter(s -> !s.isBlank());
    }
}
