package org.xplore.bluesky.poc.jexl.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class ResourceExhaustionRecoveryTest {
    @Test
    void workerIsReusableAfterEvaluationThrows() {
        try (BoundedExpressionExecutor executor = new BoundedExpressionExecutor(1)) {
            assertThrows(IllegalStateException.class, () -> executor.execute(() -> {
                throw new IllegalStateException("controlled evaluation failure");
            }, Duration.ofSeconds(1)));

            assertEquals("recovered", executor.execute(() -> "recovered", Duration.ofSeconds(1)));
        }
    }

    @Test
    void workerIsReusableAfterCooperativeTimeout() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        try (BoundedExpressionExecutor executor = new BoundedExpressionExecutor(1)) {
            assertThrows(ExpressionExecutionTimeoutException.class, () -> executor.execute(() -> {
                started.countDown();
                try {
                    new CountDownLatch(1).await();
                    return "unexpected";
                } catch (InterruptedException exception) {
                    interrupted.countDown();
                    Thread.currentThread().interrupt();
                    return "cancelled";
                }
            }, Duration.ofMillis(100)));

            assertTrue(started.await(1, TimeUnit.SECONDS));
            assertTrue(interrupted.await(1, TimeUnit.SECONDS), "Timeout should interrupt cooperative work");
            assertEquals("recovered", executeWhenAvailable(executor));
        }
    }

    @Test
    void nonCooperativeTimedOutWorkOccupiesCapacityUntilItExitsThenCapacityRecovers() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch exited = new CountDownLatch(1);
        CountDownLatch interruptionObserved = new CountDownLatch(1);
        try (BoundedExpressionExecutor executor = new BoundedExpressionExecutor(1)) {
            assertThrows(ExpressionExecutionTimeoutException.class, () -> executor.execute(() -> {
                started.countDown();
                try {
                    while (true) {
                        try {
                            if (release.await(20, TimeUnit.MILLISECONDS)) {
                                return "released";
                            }
                        } catch (InterruptedException exception) {
                            interruptionObserved.countDown();
                            // Deliberately continue to model non-cooperative computation.
                        }
                    }
                } finally {
                    exited.countDown();
                }
            }, Duration.ofMillis(100)));

            assertTrue(started.await(1, TimeUnit.SECONDS));
            assertTrue(interruptionObserved.await(1, TimeUnit.SECONDS), "Timeout should request interruption");
            assertThrows(ExpressionExecutionRejectedException.class,
                    () -> executor.execute(() -> "must be rejected", Duration.ofSeconds(1)));

            release.countDown();
            assertTrue(exited.await(1, TimeUnit.SECONDS), "Controlled task should exit after release");
            assertEquals("recovered", executeWhenAvailable(executor));
        } finally {
            release.countDown();
        }
    }

    @Test
    void repeatedShortEvaluationsDoNotExceedConfiguredCapacity() {
        try (BoundedExpressionExecutor executor = new BoundedExpressionExecutor(2)) {
            for (int i = 0; i < 100; i++) {
                int expected = i;
                assertEquals(expected, executeWhenAvailable(executor, expected));
            }
        }
    }

    private static String executeWhenAvailable(BoundedExpressionExecutor executor) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (System.nanoTime() < deadline) {
            try {
                return executor.execute(() -> "recovered", Duration.ofSeconds(1));
            } catch (ExpressionExecutionRejectedException exception) {
                Thread.sleep(10);
            }
        }
        throw new AssertionError("Executor capacity did not recover within two seconds");
    }

    private static int executeWhenAvailable(BoundedExpressionExecutor executor, int expected) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (System.nanoTime() < deadline) {
            try {
                return executor.execute(() -> expected, Duration.ofSeconds(1));
            } catch (ExpressionExecutionRejectedException exception) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Interrupted while waiting for executor capacity", interruptedException);
                }
            }
        }
        throw new AssertionError("Executor capacity did not become available within two seconds");
    }
}
