package org.xplore.bluesky.poc.jexl.benchmark.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.apache.commons.jexl3.JexlEngine;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.jexl.spring.JexlResourceProperties;
import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

class IntegrationHarnessFoundationTest {
  @Test
  void startsRealSpringConfigurationAndResolvesSingletonInfrastructure() {
    try (var context = new AnnotationConfigApplicationContext(JexlSpringConfiguration.class)) {
      assertTrue(context.isActive());
      assertTrue(context.getBean(JexlResourceProperties.class) != null);
      assertSame(context.getBean(ResourceControlConfig.class), context.getBean(ResourceControlConfig.class));
      assertSame(context.getBean(JexlEngine.class), context.getBean(JexlEngine.class));
      assertSame(context.getBean(ExpressionCompiler.class), context.getBean(ExpressionCompiler.class));
      assertSame(context.getBean(ExpressionTemplateRenderer.class),
        context.getBean(ExpressionTemplateRenderer.class));
    }
  }

  @Test
  void smokeRenderUsesTheSpringManagedCompilerAndRenderer() {
    try (var context = new AnnotationConfigApplicationContext(JexlSpringConfiguration.class)) {
      var compiler = context.getBean(ExpressionCompiler.class);
      var renderer = context.getBean(ExpressionTemplateRenderer.class);
      var resourceConfig = context.getBean(ResourceControlConfig.class);
      long compilationCountBefore = compiler.compilationCount();
      String output = renderer.renderPlainText(
        "${message}",
        new RenderingContext(Map.of("message", "JEXL-007.4.3.1-ready"), resourceConfig));

      assertEquals("JEXL-007.4.3.1-ready", output);
      assertTrue(compiler.compilationCount() > compilationCountBefore,
        "Smoke rendering must exercise the shared Spring-managed compiler");
    }
  }
}
