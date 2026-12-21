/*
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 16/12/2026 (Wednesday) 13:42
 */
package org.xplore.bluesky.poc.jexl.examples;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

import static org.junit.jupiter.api.Assertions.*;

class TemplateRenderingExampleTest {

  @Test
  void rendersTemplateWithDynamicValues() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      RenderingContext context = new RenderingContext(Map.of(
        "recipientName", "Alex",
        "taskName", "Review care plan"));

      String result = renderer.render(
        "Hello ${recipientName}, task: ${taskName}",
        context);

      assertEquals(
        "Hello Alex, task: Review care plan",
        result);
    }
  }

  @Test
  void rendersConditionalTemplate() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      String template = """
        $$if (priority)
        Urgent notification
        $$else
        Standard notification
        $$endif""";

      RenderingContext context = new RenderingContext(Map.of(
        "priority", true));

      String result = renderer.render(template, context);

      assertEquals("Urgent notification\n", result);
    }
  }

  @Test
  void rendersCollectionUsingIteration() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      String template = """
        Items:
        $$for (var item : items)
        - ${item}
        $$endfor""";

      RenderingContext context = new RenderingContext(Map.of(
        "items", List.of("Red", "Blue", "Green")));

      String result = renderer.render(template, context);

      assertEquals(
        "Items:\n- Red\n- Blue\n- Green\n",
        result);
    }
  }

  @Test
  void rendersEmptyCollectionWithoutIterationBody() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      String template = """
        Before
        $$for (var item : items)
        - ${item}
        $$endfor
        After""";

      RenderingContext context = new RenderingContext(Map.of(
        "items", List.of()));

      String result = renderer.render(template, context);

      assertEquals("Before\nAfter", result);
    }
  }

  @Test
  void rendersPlainTextWithoutHtmlEscaping() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      RenderingContext context = new RenderingContext(Map.of(
        "message", "<b>Important</b>"));

      String result = renderer.renderPlainText(
        "Message: ${message}",
        context);

      assertEquals("Message: <b>Important</b>", result);
    }
  }

  @Test
  void encodesDynamicValuesWhenRenderingHtml() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      RenderingContext context = new RenderingContext(Map.of(
        "displayName", "<script>alert('x')</script>"));

      String result = renderer.renderHtml(
        "<p>${displayName}</p>",
        context);

      assertTrue(result.contains("&lt;script&gt;"));
      assertFalse(result.contains("<script>"));
    }
  }

  @Test
  void rejectsUnsupportedTemplateDirectives() {
    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

      assertThrows(RuntimeException.class, () ->
        renderer.render(
          "$$include externalTemplate",
          new RenderingContext(Map.of())));
    }
  }
}
