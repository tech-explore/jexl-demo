package org.xplore.bluesky.poc.jexl.resource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.commons.jexl3.JexlEngine;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

class ResourceInputLimitsTest {

  @Test
  void acceptsExpressionAtConfiguredLength() {
    ResourceControlConfig config = config(7, 10, 20, 2, 3);
    ExpressionTemplateRenderer renderer = renderer(config);
    assertEquals("12345", renderer.render("${'12345'}", new RenderingContext(Map.of(), config)));
  }

  @Test
  void rejectsExpressionAboveConfiguredLengthBeforeCompilation() {
    ResourceControlConfig config = config(6, 10, 20, 2, 3);
    ExpressionCompiler compiler = new ExpressionCompiler(RestrictedJexlEngine.create(), config);
    try (ExpressionTemplateRenderer renderer = new ExpressionTemplateRenderer(compiler, config)) {
      assertThrows(IllegalArgumentException.class,
        () -> renderer.render("${'123456'}", new RenderingContext(Map.of(), config)));
      assertEquals(0, compiler.compilationCount(), "Over-limit input must be rejected before compilation");
    }
  }

  @Test
  void enforcesTopLevelContextVariableCount() {
    ResourceControlConfig config = config(10, 1, 20, 2, 3);
    assertDoesNotThrow(() -> new RenderingContext(Map.of("one", 1), config));
    assertThrows(IllegalArgumentException.class,
      () -> new RenderingContext(Map.of("one", 1, "two", 2), config));
  }

  @Test
  void enforcesContextStringAndKeyLengths() {
    ResourceControlConfig config = config(10, 2, 3, 2, 3);
    assertDoesNotThrow(() -> new RenderingContext(Map.of("key", "abc"), config));
    assertThrows(IllegalArgumentException.class,
      () -> new RenderingContext(Map.of("key", "abcd"), config));
    assertThrows(IllegalArgumentException.class,
      () -> new RenderingContext(Map.of("long-key", "a"), config));
  }

  @Test
  void enforcesEachMapAndListEntryLimit() {
    ResourceControlConfig config = config(10, 5, 10, 2, 2);
    assertDoesNotThrow(() -> new RenderingContext(Map.of("items", List.of(1, 2)), config));
    assertThrows(IllegalArgumentException.class,
      () -> new RenderingContext(Map.of("items", List.of(1, 2, 3)), config));
    assertThrows(IllegalArgumentException.class,
      () -> new RenderingContext(Map.of("items", Map.of("a", 1, "b", 2, "c", 3)), config));
  }

  @Test
  void enforcesNestedMapAndListDepth() {
    ResourceControlConfig config = config(10, 5, 20, 2, 5);
    Map<String, Object> withinLimit = Map.of("one", List.of(Map.of("value", "x")));
    assertDoesNotThrow(() -> new RenderingContext(withinLimit, config));

    Map<String, Object> beyondLimit = Map.of("one", List.of(Map.of("nested", Map.of("value", "x"))));
    assertThrows(IllegalArgumentException.class, () -> new RenderingContext(beyondLimit, config));
  }

  private static ExpressionTemplateRenderer renderer(ResourceControlConfig config) {
    JexlEngine engine = RestrictedJexlEngine.create();
    return new ExpressionTemplateRenderer(engine, config);
  }

  private static ResourceControlConfig config(int expressionLength, int variables,
                                              int stringLength, int depth, int collectionEntries) {
    return new ResourceControlConfig(expressionLength, variables, stringLength,
      depth, collectionEntries, 16_384, Duration.ofMillis(250));
  }
}
