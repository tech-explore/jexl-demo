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

    @Test void rendersIfBranchWhenConditionIsTrue() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\nHello ${name}\n$$else\nNot enabled\n$$endif";
            assertEquals("Hello Alex\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", true, "name", "Alex"))));
        }
    }

    @Test void rendersElseBranchWhenConditionIsFalse() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\nEnabled\n$$else\nDisabled\n$$endif";
            assertEquals("Disabled\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", false))));
        }
    }

    @Test void rendersConditionalSectionsWithWindowsLineEndings() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\r\nEnabled\r\n$$else\r\nDisabled\r\n$$endif";
            assertEquals("Enabled\r\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", true))));
        }
    }

    @Test void supportsNestedConditionalSections() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\n$$if (priority)\nUrgent\n$$else\nNormal\n$$endif\n$$else\nOff\n$$endif";
            assertEquals("Urgent\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", true, "priority", true))));
        }
    }

    @Test void rejectsUnmatchedConditionalDirectivesBeforeCompilation() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$if (enabled)\nHello", new RenderingContext(Map.of("enabled", true))));
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$else\nHello\n$$endif", new RenderingContext(Map.of())));
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$if (enabled)\nA\n$$else\nB\n$$else\nC\n$$endif",
                            new RenderingContext(Map.of("enabled", true))));
        }
    }

    @Test void rejectsUnsupportedTemplateDirectives() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$for (item : items)\n${item}\n$$endfor", new RenderingContext(Map.of())));
        }
    }

    @Test void rejectsInvalidConditionalExpressionBeforeTemplateCompilation() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$if (enabled &&)\nHello\n$$endif",
                            new RenderingContext(Map.of("enabled", true))));
        }
    }

    @Test void missingConditionVariableFailsPredictablyAtRenderTime() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(RuntimeException.class,
                    () -> renderer.render("$$if (missingFlag)\nHello\n$$endif", new RenderingContext(Map.of())));
        }
    }

    @Test void rejectsUnsupportedContextObjects() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("object", new Object())));
    }
}
