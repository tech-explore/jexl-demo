package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExpressionTemplateRendererTest {
    private final ExpressionTemplateRenderer renderer =
            new ExpressionTemplateRenderer(RestrictedJexlEngine.create());

    @Test void rendersWorkflowAssignment() {
        var context = new RenderingContext(Map.of("recipientName", "Alex", "taskName", "Review care plan"));
        assertEquals("Hello Alex, task: Review care plan",
                renderer.render("Hello ${recipientName}, task: ${taskName}", context));
    }

    @Test void rendersPriorityConditional() {
        var context = new RenderingContext(Map.of("priority", "HIGH"));
        assertEquals("Urgent", renderer.render("${priority == 'HIGH' ? 'Urgent' : 'Normal'}", context));
    }

    @Test void rendersComplexStringExpression() {
        var context = new RenderingContext(Map.of(
                "firstName", "Jordan", "lastName", "Lee", "region", "EU"));
        assertEquals("Hello Jordan Lee — region EU",
                renderer.render("Hello ${firstName + ' ' + lastName + ' — region ' + region}", context));
    }

    @Test void rejectsUnsupportedContextObjects() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("object", new Object())));
    }
}
