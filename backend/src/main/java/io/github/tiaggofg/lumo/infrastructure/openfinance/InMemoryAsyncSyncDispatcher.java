package io.github.tiaggofg.lumo.infrastructure.openfinance;

import io.github.tiaggofg.lumo.application.openfinance.AsyncItemSyncRunner;
import io.github.tiaggofg.lumo.application.openfinance.AsyncSyncDispatcherPort;
import io.quarkus.arc.Arc;
import io.quarkus.arc.ManagedContext;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

@ApplicationScoped
public class InMemoryAsyncSyncDispatcher implements AsyncSyncDispatcherPort {

    private static final Logger LOG = Logger.getLogger(InMemoryAsyncSyncDispatcher.class);

    private enum State {
        RUNNING,
        RUNNING_RESYNC_QUEUED
    }

    private final ExecutorService executor;
    private final BiConsumer<UUID, String> runner;
    private final ConcurrentHashMap<String, State> itemStates = new ConcurrentHashMap<>();

    @Inject
    public InMemoryAsyncSyncDispatcher(Instance<AsyncItemSyncRunner> syncRunnerInstance) {
        this(createPool(), (connectionId, externalItemId) -> {
            if (!syncRunnerInstance.isResolvable()) {
                return;
            }
            ManagedContext requestContext = Arc.container().requestContext();
            boolean activated = false;
            if (!requestContext.isActive()) {
                requestContext.activate();
                activated = true;
            }
            try {
                syncRunnerInstance.get().runAsyncItemSync(connectionId, externalItemId);
            } finally {
                if (activated) {
                    requestContext.terminate();
                }
            }
        });
    }

    InMemoryAsyncSyncDispatcher(ExecutorService executor, BiConsumer<UUID, String> runner) {
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.runner = Objects.requireNonNull(runner, "runner must not be null");
    }

    @Override
    public void dispatchItemSync(UUID connectionId, String externalItemId) {
        Objects.requireNonNull(connectionId, "connectionId must not be null");
        Objects.requireNonNull(externalItemId, "externalItemId must not be null");
        String key = connectionId + ":" + externalItemId;

        State previous = itemStates.putIfAbsent(key, State.RUNNING);
        if (previous != null) {
            itemStates.replace(key, State.RUNNING, State.RUNNING_RESYNC_QUEUED);
            return;
        }
        executor.submit(() -> executeLoop(key, connectionId, externalItemId));
    }

    private void executeLoop(String key, UUID connectionId, String externalItemId) {
        while (true) {
            try {
                runner.accept(connectionId, externalItemId);
            } catch (Exception ex) {
                LOG.warnf(ex, "Async Open Finance sync failed for connection=%s item=%s", connectionId, externalItemId);
            }
            State current = itemStates.compute(key, (k, state) -> {
                if (state == State.RUNNING_RESYNC_QUEUED) {
                    return State.RUNNING;
                }
                return null;
            });
            if (current == null) {
                return;
            }
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    private static ExecutorService createPool() {
        AtomicInteger counter = new AtomicInteger(1);
        return Executors.newFixedThreadPool(2, r -> {
            Thread thread = new Thread(r, "lumo-open-finance-sync-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
    }
}
