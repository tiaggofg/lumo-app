package io.github.tiaggofg.lumo.application.openfinance;

import java.util.UUID;

public interface AsyncItemSyncRunner {

    void runAsyncItemSync(UUID connectionId, String externalItemId);
}
