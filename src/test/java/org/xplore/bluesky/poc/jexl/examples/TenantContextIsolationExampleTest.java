package org.xplore.bluesky.poc.jexl.examples;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 16/12/2026(Wednesday) 13:44
 */

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

class TenantContextIsolationExampleTest {

  @Test
  void sharedRendererKeepsSequentialContextsIndependent() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      String template = "${tenantId}|${principal}";

      RenderingContext tenantA = new RenderingContext(Map.of(
        "tenantId", "tenant-A",
        "principal", "Alice"));

      RenderingContext tenantB = new RenderingContext(Map.of(
        "tenantId", "tenant-B",
        "principal", "Bob"));

      assertEquals(
        "tenant-A|Alice",
        renderer.render(template, tenantA));

      assertEquals(
        "tenant-B|Bob",
        renderer.render(template, tenantB));

      assertEquals(
        "tenant-A|Alice",
        renderer.render(template, tenantA));
    }
  }

  @Test
  void sharedRendererKeepsConcurrentContextsIndependent() throws Exception {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create());
         var executor = Executors.newFixedThreadPool(4)) {

      String template = "${tenantId}|${principal}|${scope}";

      List<Callable<String>> tasks = new ArrayList<>();

      for (int i = 0; i < 4; i++) {
        final int tenantNumber = i;

        tasks.add(() -> {
          RenderingContext context = new RenderingContext(Map.of(
            "tenantId", "tenant-" + tenantNumber,
            "principal", "user-" + tenantNumber,
            "scope", "scope-" + tenantNumber));

          return renderer.render(template, context);
        });
      }

      List<Future<String>> results = executor.invokeAll(tasks);

      for (int i = 0; i < results.size(); i++) {
        assertEquals(
          "tenant-" + i + "|user-" + i + "|scope-" + i,
          results.get(i).get());
      }
    }
  }
}
