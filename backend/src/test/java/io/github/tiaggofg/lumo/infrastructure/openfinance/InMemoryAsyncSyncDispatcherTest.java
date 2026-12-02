package io.github.tiaggofg.lumo.infrastructure.openfinance;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryAsyncSyncDispatcherTest {

    @Test
    void shouldCoalesceConcurrentDispatchesForSameItemIntoAtMostOneFollowUpRun() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch firstStarted = new CountDownLatch(1);
        CountDownLatch allowFirstToFinish = new CountDownLatch(1);
        CountDownLatch secondFinished = new CountDownLatch(2);
        AtomicInteger runs = new AtomicInteger(0);

        InMemoryAsyncSyncDispatcher dispatcher = new InMemoryAsyncSyncDispatcher(executor, (connId, itemId) -> {
            int run = runs.incrementAndGet();
            if (run == 1) {
                firstStarted.countDown();
                try {
                    allowFirstToFinish.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            secondFinished.countDown();
        });

        UUID connId = UUID.randomUUID();
        dispatcher.dispatchItemSync(connId, "item-1");
        assertThat(firstStarted.await(5, TimeUnit.SECONDS)).isTrue();

        // Burst of 5 events while first sync is still running
        for (int i = 0; i < 5; i++) {
            dispatcher.dispatchItemSync(connId, "item-1");
        }
        allowFirstToFinish.countDown();

        assertThat(secondFinished.await(5, TimeUnit.SECONDS)).isTrue();
        Thread.sleep(100);
        assertThat(runs.get()).isEqualTo(2);

        dispatcher.shutdown();
    }

    @Test
    void shouldRecoverAfterRunnerThrowsExceptionAndAllowNextDispatch() throws InterruptedException {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        CountDownLatch twoCalls = new CountDownLatch(2);
        AtomicInteger runs = new AtomicInteger(0);

        InMemoryAsyncSyncDispatcher dispatcher = new InMemoryAsyncSyncDispatcher(executor, (connId, itemId) -> {
            int run = runs.incrementAndGet();
            twoCalls.countDown();
            if (run == 1) {
                throw new RuntimeException("transient failure");
            }
        });

        UUID connId = UUID.randomUUID();
        dispatcher.dispatchItemSync(connId, "item-err");
        Thread.sleep(100);
        dispatcher.dispatchItemSync(connId, "item-err");

        assertThat(twoCalls.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(runs.get()).isEqualTo(2);

        dispatcher.shutdown();
    }
}
