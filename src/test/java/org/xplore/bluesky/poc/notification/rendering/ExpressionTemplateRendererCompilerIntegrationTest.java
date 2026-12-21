package org.xplore.bluesky.poc.notification.rendering;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 26/11/2026(Thursday) 17:38
 */


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

class ExpressionTemplateRendererCompilerIntegrationTest {

  @Test
  void usesInjectedCompilerForRepeatedExpressionEvaluation() {
    ResourceControlConfig config = ResourceControlConfig.DEFAULT;
    ExpressionCompiler compiler =
      new ExpressionCompiler(RestrictedJexlEngine.create(), config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config)) {
      RenderingContext context =
        new RenderingContext(Map.of("name", "Alex"));

      String template = "Hello ${name}";

      assertEquals("Hello Alex", renderer.render(template, context));
      assertEquals("Hello Alex", renderer.render(template, context));

      assertEquals(1, compiler.compilationCount());
      assertTrue(compiler.cacheHitCount() >= 1);
      assertEquals(1, compiler.cacheSize());
    }
  }

  @Test
  void usesInjectedCompilerForInterpolationAndConditionalExpressions() {
    ResourceControlConfig config = ResourceControlConfig.DEFAULT;
    ExpressionCompiler compiler =
      new ExpressionCompiler(RestrictedJexlEngine.create(), config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config)) {
      RenderingContext context = new RenderingContext(Map.of(
        "enabled", true,
        "name", "Jordan"));

      String template =
        "$$if (enabled)\n"
          + "Hello ${name}\n"
          + "$$else\n"
          + "Disabled\n"
          + "$$endif";

      assertEquals("Hello Jordan\n", renderer.render(template, context));

      assertEquals(2, compiler.compilationCount());
      assertEquals(2, compiler.cacheSize());
    }
  }

  @Test
  void usesInjectedCompilerForIterationExpressions() {
    ResourceControlConfig config = ResourceControlConfig.DEFAULT;
    ExpressionCompiler compiler =
      new ExpressionCompiler(RestrictedJexlEngine.create(), config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config)) {
      RenderingContext context = new RenderingContext(Map.of(
        "items", List.of("one", "two")));

      String template =
        "$$for (var item : items)\n"
          + "${item}\n"
          + "$$endfor";

      assertEquals("one\ntwo\n", renderer.render(template, context));

      assertEquals(2, compiler.compilationCount());
      assertEquals(2, compiler.cacheSize());
    }
  }

  @Test
  void rejectsInvalidExpressionThroughCompilerValidation() {
    ResourceControlConfig config = ResourceControlConfig.DEFAULT;
    ExpressionCompiler compiler =
      new ExpressionCompiler(RestrictedJexlEngine.create(), config);

    try (var renderer = new ExpressionTemplateRenderer(compiler, config)) {
      RenderingContext context =
        new RenderingContext(Map.of("value", 10));

      ExpressionValidationException exception = assertThrows(
        ExpressionValidationException.class,
        () -> renderer.render("${value + }", context));

      assertEquals("JEXL_SYNTAX_INVALID", exception.code());
      assertEquals(0, compiler.compilationCount());
      assertEquals(0, compiler.cacheSize());
    }
  }

  @Test
  void preservesLegacyEngineConstructor() {
    try (var renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
      RenderingContext context =
        new RenderingContext(Map.of("value", "legacy"));

      assertEquals("legacy", renderer.render("${value}", context));
    }
  }

  @Test
  void preservesLegacyEngineAndConfigurationConstructor() {
    ResourceControlConfig config = ResourceControlConfig.DEFAULT;

    try (var renderer = new ExpressionTemplateRenderer(
      RestrictedJexlEngine.create(),
      config)) {
      RenderingContext context =
        new RenderingContext(Map.of("value", "configured"));

      assertEquals("configured", renderer.render("${value}", context));
    }
  }
}
