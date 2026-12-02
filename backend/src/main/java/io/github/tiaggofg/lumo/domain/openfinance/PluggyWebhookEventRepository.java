package io.github.tiaggofg.lumo.domain.openfinance;

import java.util.UUID;

public interface PluggyWebhookEventRepository {

    boolean existsByConnectionIdAndEventId(UUID pluggyConnectionId, String eventId);

    void save(PluggyWebhookEvent event);
}
