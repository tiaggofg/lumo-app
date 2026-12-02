package io.github.tiaggofg.lumo.application.openfinance;

import java.util.Optional;

public interface OpenFinanceSettingsPort {

    int initialSyncDays();

    int incrementalOverlapDays();

    int remoteRefreshCooldownMinutes();

    int maxTransactionPages();

    Optional<String> publicBaseUrl();
}
