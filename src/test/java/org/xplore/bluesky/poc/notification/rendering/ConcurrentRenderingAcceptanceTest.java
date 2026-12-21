package org.xplore.bluesky.poc.notification.rendering;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 27/11/2026(Friday) 13:30
 */

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

class ConcurrentRenderingAcceptanceTest {

  private static final int WORKERS = 5;
  private static final int ITERATIONS = 20;

  @Test
  void CT01_concurrentSimpleExpressionsUseIndependentContexts() throws Exception {
    var config = ResourceControlConfig.DEFAULT;
    var engine = RestrictedJexlEngine.create();
    var compiler = new ExpressionCompiler(engine, config);

    JexlExpression expression = compiler.compile(
      "tenant + ':' + principal + ':' + value");

    try (ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {
      CountDownLatch ready = new CountDownLatch(WORKERS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<String>> results = new ArrayList<>();

      for (int i = 0; i < WORKERS; i++) {
        final int worker = i;

        results.add(workers.submit(() -> {
          MapContext context = new MapContext();
          context.set("tenant", "TENANT-" + worker);
          context.set("principal", "USER-" + worker);
          context.set("value", "VALUE-" + worker);

          ready.countDown();
          assertTrue(start.await(5, TimeUnit.SECONDS));

          return String.valueOf(expression.evaluate(context));
        }));
      }

      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      for (int i = 0; i < WORKERS; i++) {
        assertEquals(
          "TENANT-" + i + ":USER-" + i + ":VALUE-" + i,
          results.get(i).get(5, TimeUnit.SECONDS));
      }
    }
  }

  @Test
  void CT02_concurrentTemplateRenderingKeepsRequestStateIndependent()
    throws Exception {

    ResourceControlConfig config = configuration(WORKERS);
    var engine = RestrictedJexlEngine.create();
    var compiler = new ExpressionCompiler(engine, config);

    String template = """
      Tenant: ${tenantId}
      User: ${principalId}
      $$if (active)
      Status: Active
      $$else
      Status: Inactive
      $$endif
      $$for (var item : items)
      - ${item}
      $$endfor
      """;

    try (var renderer = new ExpressionTemplateRenderer(compiler, config);
         ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {

      CountDownLatch ready = new CountDownLatch(WORKERS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<String>> results = new ArrayList<>();

      for (int i = 0; i < WORKERS; i++) {
        final int worker = i;

        results.add(workers.submit(() -> {
          ready.countDown();
          assertTrue(start.await(5, TimeUnit.SECONDS));

          return renderer.render(template, new RenderingContext(Map.of(
            "tenantId", "TENANT-" + worker,
            "principalId", "USER-" + worker,
            "active", worker % 2 == 0,
            "items", List.of(
              "ITEM-" + worker + "-A",
              "ITEM-" + worker + "-B"))));
        }));
      }

      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      for (int i = 0; i < WORKERS; i++) {
        String output = results.get(i).get(10, TimeUnit.SECONDS);

        assertTrue(output.contains("TENANT-" + i));
        assertTrue(output.contains("USER-" + i));
        assertTrue(output.contains("ITEM-" + i + "-A"));
        assertTrue(output.contains("ITEM-" + i + "-B"));

        assertTrue(output.contains(
          i % 2 == 0 ? "Status: Active" : "Status: Inactive"));

        for (int other = 0; other < WORKERS; other++) {
          if (other != i) {
            assertFalse(output.contains("TENANT-" + other));
            assertFalse(output.contains("USER-" + other));
            assertFalse(output.contains("ITEM-" + other));
          }
        }
      }
    }
  }

  @Test
  void CT03_concurrentTenantIsolationRejectsCrossTenantOutput()
    throws Exception {

    ResourceControlConfig config = configuration(WORKERS);
    var engine = RestrictedJexlEngine.create();
    var compiler = new ExpressionCompiler(engine, config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config);
         ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {

      CountDownLatch ready = new CountDownLatch(WORKERS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<String>> results = new ArrayList<>();

      for (int i = 0; i < WORKERS; i++) {
        final int worker = i;

        results.add(workers.submit(() -> {
          ready.countDown();
          assertTrue(start.await(5, TimeUnit.SECONDS));

          return renderer.render(
            "${tenantId}|${principalId}|${secret}",
            new RenderingContext(Map.of(
              "tenantId", "TENANT-" + worker,
              "principalId", "USER-" + worker,
              "secret", "TENANT_SECRET_" + worker)));
        }));
      }

      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      for (int i = 0; i < WORKERS; i++) {
        String output = results.get(i).get(10, TimeUnit.SECONDS);

        assertTrue(output.contains("TENANT-" + i));
        assertTrue(output.contains("USER-" + i));
        assertTrue(output.contains("TENANT_SECRET_" + i));

        for (int other = 0; other < WORKERS; other++) {
          if (other != i) {
            assertFalse(output.contains("TENANT-" + other));
            assertFalse(output.contains("USER-" + other));
            assertFalse(output.contains("TENANT_SECRET_" + other));
          }
        }
      }
    }
  }

  @Test
  void CT04_sharedCompilerHandlesConcurrentCompilation() throws Exception {
    var engine = RestrictedJexlEngine.create();
    var compiler = new ExpressionCompiler(
      engine, ResourceControlConfig.DEFAULT, 32);

    try (ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {
      CountDownLatch ready = new CountDownLatch(WORKERS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<JexlExpression>> results = new ArrayList<>();

      for (int i = 0; i < WORKERS; i++) {
        final int worker = i;

        results.add(workers.submit(() -> {
          ready.countDown();
          assertTrue(start.await(5, TimeUnit.SECONDS));

          return compiler.compile("value + " + worker);
        }));
      }

      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      for (Future<JexlExpression> result : results) {
        assertNotNull(result.get(5, TimeUnit.SECONDS));
      }
    }

    assertEquals(WORKERS, compiler.compilationCount());
    assertTrue(compiler.cacheSize() <= compiler.cacheCapacity());
  }

  @Test
  void CT05_concurrentCacheHitsReuseCompiledExpression()
    throws Exception {

    var compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(),
      ResourceControlConfig.DEFAULT,
      32);

    compiler.compile("value + 1");

    long initialHits = compiler.cacheHitCount();

    try (ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {
      CountDownLatch ready = new CountDownLatch(WORKERS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<JexlExpression>> results = new ArrayList<>();

      for (int i = 0; i < WORKERS; i++) {
        results.add(workers.submit(() -> {
          ready.countDown();
          assertTrue(start.await(5, TimeUnit.SECONDS));
          return compiler.compile("value + 1");
        }));
      }

      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      for (Future<JexlExpression> result : results) {
        assertNotNull(result.get(5, TimeUnit.SECONDS));
      }
    }

    assertEquals(1, compiler.compilationCount());
    assertTrue(compiler.cacheHitCount() >= initialHits + WORKERS);
  }

  @Test
  void CT06_concurrentCacheMissesRemainConsistent() throws Exception {
    var compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(),
      ResourceControlConfig.DEFAULT,
      32);

    try (ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {
      CountDownLatch ready = new CountDownLatch(WORKERS);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<JexlExpression>> results = new ArrayList<>();

      for (int i = 0; i < WORKERS; i++) {
        results.add(workers.submit(() -> {
          ready.countDown();
          assertTrue(start.await(5, TimeUnit.SECONDS));
          return compiler.compile("sharedValue + 100");
        }));
      }

      assertTrue(ready.await(5, TimeUnit.SECONDS));
      start.countDown();

      for (Future<JexlExpression> result : results) {
        assertNotNull(result.get(5, TimeUnit.SECONDS));
      }
    }

    assertEquals(1, compiler.cacheSize());
    assertEquals(1, compiler.compilationCount());
    assertTrue(compiler.cacheHitCount() >= WORKERS - 1);
  }

  @Test
  void CT14_sharedRendererProcessesRepeatedConcurrentRequests()
    throws Exception {

    ResourceControlConfig config = configuration(WORKERS);
    var compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(), config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config);
         ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {

      List<Future<Boolean>> results = new ArrayList<>();

      for (int worker = 0; worker < WORKERS; worker++) {
        final int workerId = worker;

        results.add(workers.submit(() -> {
          for (int iteration = 0; iteration < ITERATIONS; iteration++) {
            String expected = "TENANT-" + workerId + ":" + iteration;

            String actual = renderer.render(
              "${tenantId}:${iteration}",
              new RenderingContext(Map.of(
                "tenantId", "TENANT-" + workerId,
                "iteration", iteration)));

            if (!expected.equals(actual)) {
              return false;
            }
          }

          return true;
        }));
      }

      for (Future<Boolean> result : results) {
        assertTrue(result.get(20, TimeUnit.SECONDS));
      }
    }
  }

  @Test
  void CT15_eachRenderingContextRetainsItsOwnValues()
    throws Exception {

    ResourceControlConfig config = configuration(WORKERS);
    var compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(), config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config);
         ExecutorService workers = Executors.newFixedThreadPool(WORKERS)) {

      List<Future<String>> results = new ArrayList<>();

      for (int i = 0; i < WORKERS; i++) {
        final int worker = i;

        results.add(workers.submit(() -> {
          RenderingContext context = new RenderingContext(Map.of(
            "tenantId", "TENANT-" + worker,
            "principalId", "USER-" + worker));

          return renderer.render(
            "${tenantId}:${principalId}", context);
        }));
      }

      for (int i = 0; i < WORKERS; i++) {
        assertEquals(
          "TENANT-" + i + ":USER-" + i,
          results.get(i).get(10, TimeUnit.SECONDS));
      }
    }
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
