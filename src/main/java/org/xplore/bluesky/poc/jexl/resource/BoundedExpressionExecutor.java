package org.xplore.bluesky.poc.jexl.resource;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.extern.slf4j.Slf4j;

/**
 * Executes expression work on bounded daemon workers and applies a caller deadline.
 * Admission is limited to the configured number of in-flight operations. A bounded
 * internal hand-off buffer absorbs the short interval between a completed operation
 * releasing its admission permit and its worker becoming ready for another task. It
 * cannot be used to queue additional work beyond the configured concurrency limit.
 * A task that ignores interruption retains its permit until it actually exits.
 */
@Slf4j
public final class BoundedExpressionExecutor implements AutoCloseable {
  private static final AtomicInteger THREAD_SEQUENCE = new AtomicInteger();
  private final ThreadPoolExecutor executor;
  private final Semaphore admission;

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
    this.admission = new Semaphore(maxConcurrentEvaluations);
    this.executor = new ThreadPoolExecutor(
      maxConcurrentEvaluations, maxConcurrentEvaluations, 30, TimeUnit.SECONDS,
      new ArrayBlockingQueue<>(maxConcurrentEvaluations), threadFactory,
      new ThreadPoolExecutor.AbortPolicy());
    this.executor.allowCoreThreadTimeOut(true);
  }

  public <T> T execute(Callable<T> operation, Duration timeout) {
    Objects.requireNonNull(operation, "operation");
    Objects.requireNonNull(timeout, "timeout");
    if (timeout.isZero() || timeout.isNegative()) {
      throw new IllegalArgumentException("timeout must be positive");
    }
    if (!admission.tryAcquire()) {
      log.warn("JEXL execution rejected: configured capacity is in use; activeWorkers={}, queuedTasks={}",
        executor.getActiveCount(), executor.getQueue().size());
      throw new ExpressionExecutionRejectedException(
        "JEXL evaluation capacity is unavailable; execution was rejected", null);
    }

    PermitFutureTask<T> future = new PermitFutureTask<>(operation, admission);
    try {
      executor.execute(future);
    } catch (java.util.concurrent.RejectedExecutionException exception) {
      future.releasePermit();
      log.warn("JEXL execution rejected: executor is not accepting work; activeWorkers={}, queuedTasks={}",
        executor.getActiveCount(), executor.getQueue().size());
      throw new ExpressionExecutionRejectedException(
        "JEXL evaluation capacity is unavailable; execution was rejected", exception);
    }
    try {
      return future.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
    } catch (TimeoutException exception) {
      boolean cancellationRequested = future.cancel(true);
      if (executor.remove(future)) future.releasePermit();
      log.warn("JEXL execution deadline exceeded; cancellationRequested={}", cancellationRequested);
      throw new ExpressionExecutionTimeoutException(
        "JEXL evaluation exceeded the configured deadline of " + timeout.toMillis() + " ms");
    } catch (InterruptedException exception) {
      boolean cancellationRequested = future.cancel(true);
      if (executor.remove(future)) future.releasePermit();
      log.warn("JEXL execution caller interrupted; cancellationRequested={}", cancellationRequested);
      Thread.currentThread().interrupt();
      throw new ExpressionExecutionTimeoutException("JEXL evaluation caller was interrupted");
    } catch (ExecutionException exception) {
      Throwable cause = exception.getCause();
      log.warn("JEXL worker completed with failure; causeType={}",
        cause == null ? "unknown" : cause.getClass().getName());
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
    log.debug("Shutting down bounded JEXL executor; activeWorkers={}, queuedTasks={}",
      executor.getActiveCount(), executor.getQueue().size());
    for (Runnable task : executor.shutdownNow()) {
      if (task instanceof PermitFutureTask<?> futureTask) {
        futureTask.cancel(false);
        futureTask.releasePermit();
      }
    }
  }

  private static final class PermitFutureTask<T> extends FutureTask<T> {
    private final PermitLease permitLease;

    private PermitFutureTask(Callable<T> operation, Semaphore admission) {
      this(operation, new PermitLease(admission));
    }

    private PermitFutureTask(Callable<T> operation, PermitLease permitLease) {
      super(() -> {
        try {
          return operation.call();
        } finally {
          permitLease.release();
        }
      });
      this.permitLease = permitLease;
    }

    @Override
    public void run() {
      try {
        super.run();
      } finally {
        permitLease.release();
      }
    }

    private void releasePermit() {
      permitLease.release();
    }
  }

  private static final class PermitLease {
    private final Semaphore admission;
    private final AtomicBoolean released = new AtomicBoolean();

    private PermitLease(Semaphore admission) {
      this.admission = admission;
    }

    private void release() {
      if (released.compareAndSet(false, true)) admission.release();
    }
  }
}
