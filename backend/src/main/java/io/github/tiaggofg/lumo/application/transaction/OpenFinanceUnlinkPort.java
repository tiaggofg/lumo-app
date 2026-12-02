package io.github.tiaggofg.lumo.application.transaction;

import java.time.Instant;
import java.util.UUID;

public interface OpenFinanceUnlinkPort {

    void unlinkTransaction(UUID transactionId, Instant now);
}
