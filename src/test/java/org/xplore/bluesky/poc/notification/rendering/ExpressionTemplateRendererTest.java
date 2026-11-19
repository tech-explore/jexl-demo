package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExpressionTemplateRendererTest {
    @Test void rendersStaticTextAndMultipleExpressions() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            var context = new RenderingContext(Map.of("recipientName", "Alex", "taskName", "Review care plan"));
            assertEquals("Hello Alex, task: Review care plan",
                    renderer.render("Hello ${recipientName}, task: ${taskName}", context));
        }
    }

    @Test void rendersExpressionComposition() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            var context = new RenderingContext(Map.of("firstName", "Jordan", "lastName", "Lee", "region", "EU"));
            assertEquals("Hello Jordan Lee — region EU",
                    renderer.render("Hello ${firstName + ' ' + lastName} — region ${region}", context));
        }
    }

    @Test void preservesStaticTextWithoutExpressions() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertEquals("Plain text\nwith two lines",
                    renderer.render("Plain text\nwith two lines", new RenderingContext(Map.of())));
        }
    }

    @Test void rejectsScriptDirectivesUntilConditionalAndIterationTasks() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$ if (enabled) {\nHello\n$$ }",
                            new RenderingContext(Map.of("enabled", true))));
        }
    }

    @Test void rejectsUnsupportedContextObjects() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("object", new Object())));
    }
}
