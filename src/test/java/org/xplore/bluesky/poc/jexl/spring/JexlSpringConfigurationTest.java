package org.xplore.bluesky.poc.jexl.spring;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 26/11/2026(Thursday) 23:33
 */

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionRejectedException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;

class JexlSpringConfigurationTest {

  private final ApplicationContextRunner contextRunner =
    new ApplicationContextRunner()
      .withUserConfiguration(JexlSpringConfiguration.class);

  @Test
  void createsRequiredSingletonInfrastructureBeans() {
    contextRunner.run(context -> {
      //assertEquals(null, context.getStartupFailure());
      assertNull(context.getStartupFailure());
      assertNotNull(context.getBean(ResourceControlConfig.class));
      assertNotNull(context.getBean(org.apache.commons.jexl3.JexlEngine.class));
      assertNotNull(context.getBean(ExpressionCompiler.class));
      assertNotNull(context.getBean(ExpressionTemplateRenderer.class));

      assertSame(
        context.getBean(ExpressionCompiler.class),
        context.getBean(ExpressionCompiler.class));

      assertSame(
        context.getBean(ExpressionTemplateRenderer.class),
        context.getBean(ExpressionTemplateRenderer.class));
    });
  }

  @Test
  void bindsExternalPropertiesIntoImmutableResourceControlConfig() {
    contextRunner
      .withPropertyValues(
        "jexl.resource.max-expression-length=2048",
        "jexl.resource.max-context-variables=25",
        "jexl.resource.max-context-string-length=2048",
        "jexl.resource.max-context-nesting-depth=6",
        "jexl.resource.max-collection-entries=75",
        "jexl.resource.max-expression-nesting-depth=12",
        "jexl.resource.max-expression-tokens=128",
        "jexl.resource.max-expression-operators=32",
        "jexl.resource.max-rendered-output-length=8192",
        "jexl.resource.execution-timeout=750ms",
        "jexl.resource.max-concurrent-evaluations=3",
        "jexl.resource.max-template-iterations=500")
      .run(context -> {
        //assertEquals(null, context.getStartupFailure());
        assertNull(context.getStartupFailure());

        ResourceControlConfig expected = new ResourceControlConfig(
          2048,
          25,
          2048,
          6,
          75,
          12,
          128,
          32,
          8192,
          java.time.Duration.ofMillis(750),
          3,
          500);

        assertEquals(
          expected,
          context.getBean(ResourceControlConfig.class));
      });
  }

  @Test
  void usesExistingCoreDefaultsWhenNoPropertiesAreSpecified() {
    contextRunner.run(context -> {
      //assertEquals(null, context.getStartupFailure());
      assertNull(context.getStartupFailure());
      assertEquals(
        ResourceControlConfig.DEFAULT,
        context.getBean(ResourceControlConfig.class));
    });
  }

  @Test
  void rendererUsesTheSpringManagedExpressionCompiler() {
    contextRunner.run(context -> {
      ExpressionCompiler compiler =
        context.getBean(ExpressionCompiler.class);
      ExpressionTemplateRenderer renderer =
        context.getBean(ExpressionTemplateRenderer.class);

      assertEquals(
        "Hello Ada",
        renderer.render(
          "Hello ${name}",
          new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
            java.util.Map.of("name", "Ada"))));

      assertEquals(
        "Hello Ada",
        renderer.render(
          "Hello ${name}",
          new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
            java.util.Map.of("name", "Ada"))));

      assertEquals(1, compiler.compilationCount());
      assertEquals(1, compiler.cacheHitCount());
      assertEquals(1, compiler.cacheSize());
    });
  }

  @Test
  void closesRendererOwnedExecutorWhenApplicationContextCloses() {
    AtomicReference<ExpressionTemplateRenderer> rendererReference =
      new AtomicReference<>();

    contextRunner.run(context -> {
      ExpressionTemplateRenderer renderer =
        context.getBean(ExpressionTemplateRenderer.class);

      assertEquals(
        "Ready",
        renderer.render(
          "Ready",
          new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
            java.util.Map.of())));

      rendererReference.set(renderer);
    });

    assertNotNull(rendererReference.get());

    /*assertThrows(
      RejectedExecutionException.class,
      () -> rendererReference.get().render(
        "After shutdown",
        new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
          java.util.Map.of())));*/
    assertThrows(
      ExpressionExecutionRejectedException.class,
      () -> rendererReference.get().render(
        "After shutdown",
        new org.xplore.bluesky.poc.notification.rendering.RenderingContext(
          java.util.Map.of())));
  }
}