package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

/** Regression coverage for tenant-like request isolation; this PoC does not implement tenant authorization. */
class TenantContextIsolationTest {
  @Test
  void sharedCompiledExpressionDoesNotShareEvaluationContextBetweenTenants() {
    ExpressionCompiler compiler = new ExpressionCompiler(
      RestrictedJexlEngine.create(), ResourceControlConfig.DEFAULT, 8);
    var compiled = compiler.compile("tenantLabel + ':' + userLabel");
    MapContext tenantA = new MapContext();
    tenantA.set("tenantLabel", "tenant-A");
    tenantA.set("userLabel", "Alice");
    MapContext tenantB = new MapContext();
    tenantB.set("tenantLabel", "tenant-B");
    tenantB.set("userLabel", "Bob");
    assertEquals("tenant-A:Alice", compiled.evaluate(tenantA));
    assertEquals("tenant-B:Bob", compiled.evaluate(tenantB));
    assertSame(compiled, compiler.compile("tenantLabel + ':' + userLabel"));
    assertEquals(1, compiler.compilationCount());
  }

  @Test
  void sharedRendererKeepsConcurrentTenantContextsIndependent() throws Exception {
    ResourceControlConfig d = ResourceControlConfig.DEFAULT;
    ResourceControlConfig config = new ResourceControlConfig(d.maxExpressionLength(), d.maxContextVariables(),
      d.maxContextStringLength(), d.maxContextNestingDepth(), d.maxCollectionEntries(),
      d.maxExpressionNestingDepth(), d.maxExpressionTokens(), d.maxExpressionOperators(),
      d.maxRenderedOutputLength(), d.executionTimeout(), 8);
    try (ExpressionTemplateRenderer renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create(), config);
         var callers = Executors.newFixedThreadPool(8)) {
      CountDownLatch ready = new CountDownLatch(8);
      CountDownLatch start = new CountDownLatch(1);
      List<Future<String>> results = new ArrayList<>();
      for (int i = 0; i < 8; i++) {
        final int tenant = i;
        results.add(callers.submit(() -> {
          ready.countDown();
          if (!start.await(2, TimeUnit.SECONDS)) throw new IllegalStateException("Concurrent start timed out");
          RenderingContext context = new RenderingContext(Map.of("tenantId", "tenant-" + tenant,
            "principal", "user-" + tenant, "scope", "scope-" + tenant), config);
          return renderer.render("${tenantId}|${principal}|${scope}", context);
        }));
      }
      org.junit.jupiter.api.Assertions.assertTrue(ready.await(2, TimeUnit.SECONDS));
      start.countDown();
      for (int i = 0; i < results.size(); i++) {
        assertEquals("tenant-" + i + "|user-" + i + "|scope-" + i,
          results.get(i).get(4, TimeUnit.SECONDS));
      }
    }
  }

  @Test
  void separateCompilersDoNotShareCacheEntries() {
    ExpressionCompiler first = new ExpressionCompiler(RestrictedJexlEngine.create(), ResourceControlConfig.DEFAULT, 4);
    ExpressionCompiler second = new ExpressionCompiler(RestrictedJexlEngine.create(), ResourceControlConfig.DEFAULT, 4);
    var firstExpression = first.compile("value + 1");
    var secondExpression = second.compile("value + 1");
    assertNotSame(firstExpression, secondExpression);
    assertEquals(1, first.cacheSize());
    assertEquals(1, second.cacheSize());
  }
}
