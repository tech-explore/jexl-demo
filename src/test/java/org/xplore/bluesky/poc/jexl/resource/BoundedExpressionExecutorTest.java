package org.xplore.bluesky.poc.jexl.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class BoundedExpressionExecutorTest {
    @Test
    void returnsResultWhenOperationCompletesWithinDeadline() {
        try (var executor = new BoundedExpressionExecutor()) {
            assertEquals("ok", executor.execute(() -> "ok", Duration.ofSeconds(1)));
        }
    }

    @Test
    void reportsTimeoutAndInterruptsCooperativeOperation() throws Exception {
        try (var executor = new BoundedExpressionExecutor()) {
            CountDownLatch interrupted = new CountDownLatch(1);
            assertThrows(ExpressionExecutionTimeoutException.class, () -> executor.execute(() -> {
                try {
                    Thread.sleep(10_000);
                } catch (InterruptedException exception) {
                    interrupted.countDown();
                    throw exception;
                }
                return null;
            }, Duration.ofMillis(50)));
            assertTrue(interrupted.await(1, TimeUnit.SECONDS), "timed-out task should receive interruption");
        }
    }

    @Test
    void rejectsNewWorkWhenPriorTaskIgnoresInterruption() throws Exception {
        try (var executor = new BoundedExpressionExecutor()) {
            CountDownLatch started = new CountDownLatch(1);
            CountDownLatch release = new CountDownLatch(1);
            assertThrows(ExpressionExecutionTimeoutException.class, () -> executor.execute(() -> {
                started.countDown();
                while (release.getCount() != 0) {
                    try {
                        release.await(10, TimeUnit.MILLISECONDS);
                    } catch (InterruptedException ignored) {
                        // Deliberately simulate work that does not cooperate with cancellation.
                    }
                }
                return null;
            }, Duration.ofMillis(50)));
            assertTrue(started.await(1, TimeUnit.SECONDS));
            assertThrows(ExpressionExecutionRejectedException.class,
                    () -> executor.execute(() -> "must not run", Duration.ofMillis(50)));
            release.countDown();
        }
    }

    @Test
    void rejectsNonPositiveDeadline() {
        try (var executor = new BoundedExpressionExecutor()) {
            assertThrows(IllegalArgumentException.class,
                    () -> executor.execute(() -> "x", Duration.ZERO));
        }
    }
}
