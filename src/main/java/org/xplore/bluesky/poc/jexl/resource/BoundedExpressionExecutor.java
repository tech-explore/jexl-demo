package org.xplore.bluesky.poc.jexl.resource;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Executes expression work on a bounded daemon worker and applies a caller deadline.
 * The single-worker, zero-queue policy prevents timed-out work from causing unbounded
 * worker or queue growth. It intentionally fails closed while an earlier task remains
 * stuck and ignores interruption.
 */
public final class BoundedExpressionExecutor implements AutoCloseable {
    private static final AtomicInteger THREAD_SEQUENCE = new AtomicInteger();
    private final ThreadPoolExecutor executor;

    public BoundedExpressionExecutor() {
        this(1);
    }

    public BoundedExpressionExecutor(int maxConcurrentEvaluations) {
        if (maxConcurrentEvaluations <= 0) {
            throw new IllegalArgumentException("maxConcurrentEvaluations must be positive");
        }
        ThreadFactory threadFactory = task -> {
            Thread thread = new Thread(task, "jexl-evaluation-" + THREAD_SEQUENCE.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        this.executor = new ThreadPoolExecutor(
                maxConcurrentEvaluations, maxConcurrentEvaluations, 30, TimeUnit.SECONDS,
                new SynchronousQueue<>(), threadFactory,
                new ThreadPoolExecutor.AbortPolicy());
        this.executor.allowCoreThreadTimeOut(true);
    }

    public <T> T execute(Callable<T> operation, Duration timeout) {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        final Future<T> future;
        try {
            future = executor.submit(operation);
        } catch (java.util.concurrent.RejectedExecutionException exception) {
            throw new ExpressionExecutionRejectedException(
                    "JEXL evaluation capacity is unavailable; execution was rejected", exception);
        }
        try {
            return future.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException exception) {
            future.cancel(true);
            throw new ExpressionExecutionTimeoutException(
                    "JEXL evaluation exceeded the configured deadline of " + timeout.toMillis() + " ms");
        } catch (InterruptedException exception) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new ExpressionExecutionTimeoutException("JEXL evaluation caller was interrupted");
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("JEXL evaluation failed", cause);
        }
    }

    /** Requests worker shutdown; interruption still cannot guarantee termination of hostile code. */
    @Override
    public void close() {
        executor.shutdownNow();
    }
}
