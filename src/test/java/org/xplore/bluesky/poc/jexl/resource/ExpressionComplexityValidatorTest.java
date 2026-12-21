package org.xplore.bluesky.poc.jexl.resource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

class ExpressionComplexityValidatorTest {
  @Test
  void acceptsExpressionWithinNestingTokenAndOperatorLimits() {
    ExpressionComplexityValidator validator = new ExpressionComplexityValidator(config(3, 20, 5));
    assertDoesNotThrow(() -> validator.validate("((value + 1) * 2) == 8"));
  }

  @Test
  void acceptsEachComplexityDimensionAtItsExactConfiguredBoundary() {
    assertDoesNotThrow(() -> new ExpressionComplexityValidator(config(1, 3, 1)).validate("(1)"));
    assertDoesNotThrow(() -> new ExpressionComplexityValidator(config(1, 3, 1)).validate("a+1"));
    assertDoesNotThrow(() -> new ExpressionComplexityValidator(config(1, 5, 2)).validate("a+1+b"));
  }

  @Test
  void rejectsExcessiveExpressionNesting() {
    ExpressionComplexityValidator validator = new ExpressionComplexityValidator(config(2, 100, 100));
    assertThrows(IllegalArgumentException.class, () -> validator.validate("(((1)))"));
  }

  @Test
  void rejectsExcessiveTokenCount() {
    ExpressionComplexityValidator validator = new ExpressionComplexityValidator(config(10, 5, 100));
    assertThrows(IllegalArgumentException.class, () -> validator.validate("a + b + c + d"));
  }

  @Test
  void rejectsExcessiveOperatorCount() {
    ExpressionComplexityValidator validator = new ExpressionComplexityValidator(config(10, 100, 2));
    assertThrows(IllegalArgumentException.class, () -> validator.validate("a + b * c - d"));
  }

  @Test
  void ignoresOperatorCharactersInsideStringLiterals() {
    ExpressionComplexityValidator validator = new ExpressionComplexityValidator(config(2, 10, 1));
    assertDoesNotThrow(() -> validator.validate("'a + b * c' == text"));
  }

  @Test
  void rendererRejectsComplexityBeforeJexlCompilation() {
    ResourceControlConfig config = config(2, 10, 1);
    ExpressionTemplateRenderer renderer = new ExpressionTemplateRenderer(
      RestrictedJexlEngine.create(), config);
    assertThrows(IllegalArgumentException.class,
      () -> renderer.render("${a + b * c}", new RenderingContext(Map.of("a", 1, "b", 2, "c", 3), config)));
  }

  private static ResourceControlConfig config(int depth, int tokens, int operators) {
    return new ResourceControlConfig(4_096, 50, 4_096, 8, 100,
      depth, tokens, operators, 16_384, Duration.ofMillis(250));
  }
}
