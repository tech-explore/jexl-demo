package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

class RenderedOutputLimitTest {
    private static ResourceControlConfig config(int outputLimit) {
        return new ResourceControlConfig(4096, 50, 4096, 8, 100, 16, 256, 64,
                outputLimit, Duration.ofMillis(250));
    }

    @Test
    void acceptsOutputAtExactLimit() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create(), config(10))) {
            assertEquals("Hello Alex", renderer.render("Hello ${name}",
                    new RenderingContext(Map.of("name", "Alex"))));
        }
    }

    @Test
    void rejectsLiteralTemplateOutputBeyondLimit() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create(), config(5))) {
            assertThrows(RenderedOutputLimitException.class,
                    () -> renderer.render("123456", new RenderingContext(Map.of())));
        }
    }

    @Test
    void rejectsExpressionExpansionBeyondLimit() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create(), config(5))) {
            assertThrows(RenderedOutputLimitException.class,
                    () -> renderer.render("${value}",
                            new RenderingContext(Map.of("value", "123456"))));
        }
    }

    @Test
    void accountsForCombinedLiteralAndExpressionOutput() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create(), config(7))) {
            assertThrows(RenderedOutputLimitException.class,
                    () -> renderer.render("Hi ${name}!",
                            new RenderingContext(Map.of("name", "Alex"))));
        }
    }
}
