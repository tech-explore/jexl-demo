package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class OutputSanitizationBoundaryTest {
    @Test
    void distinguishesDynamicOutputEncodingFromSanitization() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String result = renderer.renderHtml("<p>${value}</p>",
                    new RenderingContext(Map.of("value", "<img src=x onerror=alert(1)>")));
            assertEquals("<p>&lt;img src=x onerror=alert(1)&gt;</p>", result);
        }
    }

    @Test
    void preservesTrustedStaticMarkupWithoutClaimingToSanitizeIt() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "<script>trustedTemplateCode()</script><p>${value}</p>";
            String result = renderer.renderHtml(template,
                    new RenderingContext(Map.of("value", "<script>untrusted()</script>")));
            assertEquals("<script>trustedTemplateCode()</script><p>"
                    + "&lt;script&gt;untrusted()&lt;/script&gt;</p>", result);
        }
    }

    @Test
    void rejectsUnsupportedDangerousInterpolationContextsInsteadOfSanitizingThem() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(IllegalArgumentException.class,
                    () -> renderer.renderHtml("<script>${value}</script>",
                            new RenderingContext(Map.of("value", "alert(1)"))));
            assertThrows(IllegalArgumentException.class,
                    () -> renderer.renderHtml("<div onclick=\"${value}\">x</div>",
                            new RenderingContext(Map.of("value", "alert(1)"))));
            assertThrows(IllegalArgumentException.class,
                    () -> renderer.renderHtml("<div style=\"${value}\">x</div>",
                            new RenderingContext(Map.of("value", "color:red"))));
        }
    }

    @Test
    void rejectsUnsafeUrlRatherThanAttemptingToSanitizeIt() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(IllegalArgumentException.class,
                    () -> renderer.renderHtml("<a href=\"${target}\">open</a>",
                            new RenderingContext(Map.of("target", "javascript:alert(1)"))));
        }
    }

    @Test
    void doesNotReturnPartialOutputWhenRenderingFails() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(IllegalArgumentException.class,
                    () -> renderer.renderHtml("<p>prefix</p><script>${value}</script>",
                            new RenderingContext(Map.of("value", "unsafe"))));
        }
    }
}
