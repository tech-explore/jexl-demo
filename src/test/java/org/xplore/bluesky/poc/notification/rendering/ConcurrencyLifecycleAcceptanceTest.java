package org.xplore.bluesky.poc.notification.rendering;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 27/11/2026(Friday) 14:30
 */

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.apache.commons.jexl3.JexlExpression;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionRejectedException;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

class ConcurrencyLifecycleAcceptanceTest {

  private static final int WORKERS = 4;
  private static final int BATCHES = 10;
  private static final int REQUESTS_PER_BATCH = 10;

  @Test
  void CT07_cacheRemainsBoundedUnderConcurrentPressure()
    throws Exception {

    int cacheCapacity = 8;

    var compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(),
      ResourceControlConfig.DEFAULT,
      cacheCapacity);

    try (ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {
      CountDownLatch ready = new CountDownLatch(WORKERS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<Void>> results = new ArrayList<>();

      for (int worker = 0; worker < WORKERS; worker++) {
        final int workerId = worker;

        results.add(workers.submit(() -> {
          ready.countDown();
          assertTrue(start.await(5, TimeUnit.SECONDS));

          for (int iteration = 0; iteration < 50; iteration++) {
            String source =
              "value + " + (workerId * 100 + iteration);

            JexlExpression expression = compiler.compile(source);
            assertNotNull(expression);

            MapContext context = new MapContext();
            context.set("value", 1);

            assertEquals(
              workerId * 100 + iteration + 1,
              expression.evaluate(context));
          }

          return null;
        }));
      }

      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      for (Future<Void> result : results) {
        result.get(20, TimeUnit.SECONDS);
      }
    }

    assertTrue(compiler.cacheSize() <= cacheCapacity);

    long previousCompilationCount = compiler.compilationCount();

    compiler.compile("value + 0");

    assertEquals(
      previousCompilationCount + 1,
      compiler.compilationCount());

    assertTrue(compiler.cacheSize() <= cacheCapacity);
  }

  @Test
  void CT17_repeatedConcurrentBatchesCompleteWithoutStuckRequests()
    throws Exception {

    ResourceControlConfig config = configuration(WORKERS);
    var compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(), config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config);
         ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {

      for (int batch = 0; batch < BATCHES; batch++) {
        CountDownLatch ready = new CountDownLatch(WORKERS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();

        final int batchNumber = batch;

        for (int worker = 0; worker < WORKERS; worker++) {
          final int workerId = worker;

          results.add(workers.submit(() -> {
            ready.countDown();
            assertTrue(start.await(5, TimeUnit.SECONDS));

            int completed = 0;

            for (int request = 0;
                 request < REQUESTS_PER_BATCH;
                 request++) {

              int value = batchNumber * 1000
                + workerId * 100
                + request;

              String output = renderer.render(
                "${tenantId}:${value}",
                new RenderingContext(Map.of(
                  "tenantId", "TENANT-" + workerId,
                  "value", value)));

              assertEquals(
                "TENANT-" + workerId + ":" + value,
                output);

              completed++;
            }

            return completed;
          }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        for (Future<Integer> result : results) {
          assertEquals(
            REQUESTS_PER_BATCH,
            result.get(30, TimeUnit.SECONDS));
        }
      }

      String finalOutput = renderer.render(
        "${status}",
        new RenderingContext(Map.of("status", "HEALTHY")));

      assertEquals("HEALTHY", finalOutput);
      assertTrue(compiler.cacheSize() <= compiler.cacheCapacity());
    }
  }

  @Test
  void CT18_rendererShutdownRejectsSubsequentWork() {
    ResourceControlConfig config = configuration(1);
    var compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(), config);

    var renderer = new ExpressionTemplateRenderer(compiler, config);

    assertEquals(
      "BEFORE-SHUTDOWN",
      renderer.render(
        "${status}",
        new RenderingContext(Map.of("status", "BEFORE-SHUTDOWN"))));

    renderer.close();

    assertThrows(
      ExpressionExecutionRejectedException.class,
      () -> renderer.render(
        "${status}",
        new RenderingContext(Map.of("status", "AFTER-SHUTDOWN"))));

    assertFalse(compiler.cacheSize() < 0);
  }

  private static ResourceControlConfig configuration(int concurrency) {
    ResourceControlConfig defaults = ResourceControlConfig.DEFAULT;

    return new ResourceControlConfig(
      defaults.maxExpressionLength(),
      defaults.maxContextVariables(),
      defaults.maxContextStringLength(),
      defaults.maxContextNestingDepth(),
      defaults.maxCollectionEntries(),
      defaults.maxExpressionNestingDepth(),
      defaults.maxExpressionTokens(),
      defaults.maxExpressionOperators(),
      defaults.maxRenderedOutputLength(),
      defaults.executionTimeout(),
      concurrency,
      defaults.maxTemplateIterations());
  }
}
