
package org.xplore.bluesky.poc.jexl.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

class BoundedExpressionExecutorConcurrencyTest {

  @Test
  void CT08_executionWithinConfiguredCapacityIsAccepted()
    throws Exception {

    int capacity = 2;

    try (var executor = new BoundedExpressionExecutor(capacity);
         ExecutorService callers = Executors.newFixedThreadPool(capacity)) {

      CountDownLatch started = new CountDownLatch(capacity);
      CountDownLatch release = new CountDownLatch(1);

      Future<String> first = callers.submit(() ->
        executor.execute(() -> {
          started.countDown();
          assertTrue(release.await(5, TimeUnit.SECONDS));
          return "FIRST";
        }, Duration.ofSeconds(5)));

      Future<String> second = callers.submit(() ->
        executor.execute(() -> {
          started.countDown();
          assertTrue(release.await(5, TimeUnit.SECONDS));
          return "SECOND";
        }, Duration.ofSeconds(5)));

      assertTrue(started.await(5, TimeUnit.SECONDS));

      release.countDown();

      assertEquals("FIRST", first.get(5, TimeUnit.SECONDS));
      assertEquals("SECOND", second.get(5, TimeUnit.SECONDS));
    }
  }

  @Test
  void CT09_executorRejectsWorkBeyondConfiguredCapacity()
    throws Exception {

    try (var executor = new BoundedExpressionExecutor(2);
         ExecutorService callers = Executors.newFixedThreadPool(2)) {

      CountDownLatch started = new CountDownLatch(2);
      CountDownLatch release = new CountDownLatch(1);

      Future<String> first = callers.submit(() ->
        executor.execute(() -> {
          started.countDown();
          release.await();
          return "FIRST";
        }, Duration.ofSeconds(5)));

      Future<String> second = callers.submit(() ->
        executor.execute(() -> {
          started.countDown();
          release.await();
          return "SECOND";
        }, Duration.ofSeconds(5)));

      assertTrue(started.await(5, TimeUnit.SECONDS));

      assertThrows(
        ExpressionExecutionRejectedException.class,
        () -> executor.execute(
          () -> "EXCESS",
          Duration.ofSeconds(2)));

      release.countDown();

      assertEquals("FIRST", first.get(5, TimeUnit.SECONDS));
      assertEquals("SECOND", second.get(5, TimeUnit.SECONDS));
    }
  }

  @Test
  void CT10_executorRecoversAfterSaturation()
    throws Exception {

    try (var executor = new BoundedExpressionExecutor(1);
         ExecutorService callers = Executors.newSingleThreadExecutor()) {

      CountDownLatch started = new CountDownLatch(1);
      CountDownLatch release = new CountDownLatch(1);

      Future<String> first = callers.submit(() ->
        executor.execute(() -> {
          started.countDown();
          release.await();
          return "FIRST";
        }, Duration.ofSeconds(5)));

      assertTrue(started.await(5, TimeUnit.SECONDS));

      assertThrows(
        ExpressionExecutionRejectedException.class,
        () -> executor.execute(
          () -> "REJECTED",
          Duration.ofSeconds(2)));

      release.countDown();

      assertEquals("FIRST", first.get(5, TimeUnit.SECONDS));

      assertEquals(
        "RECOVERED",
        executor.execute(
          () -> "RECOVERED",
          Duration.ofSeconds(5)));
    }
  }

  @Test
  void CT11_executionTimeoutIsPropagated()
    throws Exception {

    try (var executor = new BoundedExpressionExecutor(1)) {
      CountDownLatch started = new CountDownLatch(1);

      assertThrows(
        ExpressionExecutionTimeoutException.class,
        () -> executor.execute(() -> {
          started.countDown();
          new CountDownLatch(1).await();
          return "TOO LATE";
        }, Duration.ofMillis(150)));

      assertTrue(started.await(2, TimeUnit.SECONDS));
    }
  }

  @Test
  void CT12_timeoutRequestsCancellationAndReleasesCapacity()
    throws Exception {

    AtomicBoolean interrupted = new AtomicBoolean();
    CountDownLatch started = new CountDownLatch(1);
    CountDownLatch cancellationObserved = new CountDownLatch(1);

    try (var executor = new BoundedExpressionExecutor(1)) {
      assertThrows(
        ExpressionExecutionTimeoutException.class,
        () -> executor.execute(() -> {
          started.countDown();

          try {
            new CountDownLatch(1).await();
          } catch (InterruptedException exception) {
            interrupted.set(true);
            cancellationObserved.countDown();
            throw exception;
          }

          return "UNEXPECTED";
        }, Duration.ofMillis(150)));

      assertTrue(started.await(2, TimeUnit.SECONDS));
      assertTrue(cancellationObserved.await(2, TimeUnit.SECONDS));
      assertTrue(interrupted.get());

      assertEquals(
        "AFTER-CANCELLATION",
        executor.execute(
          () -> "AFTER-CANCELLATION",
          Duration.ofSeconds(2)));
    }
  }

  @Test
  void CT13_individualFailureDoesNotDestabilizeExecutor() {
    try (var executor = new BoundedExpressionExecutor(1)) {
      assertThrows(
        IllegalArgumentException.class,
        () -> executor.execute(
          () -> {
            throw new IllegalArgumentException("Expected test failure");
          },
          Duration.ofSeconds(2)));

      assertEquals(
        "HEALTHY",
        executor.execute(
          () -> "HEALTHY",
          Duration.ofSeconds(2)));
    }
  }


  @Test
  void repeatedSequentialSubmissionsDoNotHitWorkerHandoffRace() {
    for (int capacity : List.of(1, 2, 4, 8)) {
      try (var executor = new BoundedExpressionExecutor(capacity)) {
        for (int iteration = 0; iteration < 2_000; iteration++) {
          int expected = iteration;
          assertEquals(expected, executor.execute(() -> expected, Duration.ofSeconds(2)),
            "Sequential execution should remain admissible at capacity " + capacity
              + " on iteration " + iteration);
        }
      }
    }
  }

  @Test
  void permitsConfiguredConcurrentEvaluationsAndRejectsOverflow() throws Exception {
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
