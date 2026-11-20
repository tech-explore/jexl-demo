package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PlainTextOutputHandlingTest {
    @Test
    void preservesSpecialCharactersAndMarkupAsLiteralPlainText() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String value = "<script>alert(1) & \"quoted\" 'text'</script>";
            assertEquals("Message: " + value, renderer.renderPlainText("Message: ${value}",
                    new RenderingContext(Map.of("value", value))));
        }
    }

    @Test
    void preservesLfCrLfAndTrailingNewlinesExactly() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "first\n${middle}\r\nlast\n";
            assertEquals("first\nsecond\r\nlast\n", renderer.renderPlainText(template,
                    new RenderingContext(Map.of("middle", "second"))));
        }
    }

    @Test
    void preservesNewlinesAndSpecialCharactersInsideDynamicValues() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String value = "one\ntwo & <three>\r\nfour";
            assertEquals(value, renderer.renderPlainText("${value}",
                    new RenderingContext(Map.of("value", value))));
        }
    }

    @Test
    void legacyRenderMethodRemainsEquivalentToExplicitPlainTextMethod() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "<p>${value}</p>\n";
            RenderingContext context = new RenderingContext(Map.of("value", "<unsafe> & data"));
            assertEquals(renderer.render(template, context), renderer.renderPlainText(template, context));
        }
    }
}
