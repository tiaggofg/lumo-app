package io.github.tiaggofg.lumo.application.openfinance;

import java.util.UUID;

public interface AsyncSyncDispatcherPort {

    void dispatchItemSync(UUID connectionId, String externalItemId);
}
