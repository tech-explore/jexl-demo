package org.xplore.bluesky.poc.jexl.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class BoundedExpressionExecutorConcurrencyTest {
    @Test
    void permitsConfiguredConcurrentEvaluationsAndRejectsOverflowWithoutQueueing() throws Exception {
        int capacity = 3;
        CountDownLatch started = new CountDownLatch(capacity);
        CountDownLatch release = new CountDownLatch(1);
        try (BoundedExpressionExecutor executor = new BoundedExpressionExecutor(capacity);
             var callers = Executors.newFixedThreadPool(capacity)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < capacity; i++) {
                final int value = i;
                futures.add(callers.submit(() -> executor.execute(() -> {
                    started.countDown();
                    if (!release.await(2, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Worker release timed out");
                    }
                    return value;
                }, Duration.ofSeconds(3))));
            }
            assertTrue(started.await(2, TimeUnit.SECONDS), "All configured workers should start");
            assertThrows(ExpressionExecutionRejectedException.class,
                    () -> executor.execute(() -> 99, Duration.ofSeconds(1)));
            release.countDown();
            for (int i = 0; i < futures.size(); i++) {
                assertEquals(i, futures.get(i).get(3, TimeUnit.SECONDS));
            }
        } finally {
            release.countDown();
        }
    }
}
