package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class HtmlUntrustedInputContextTest {
    @Test
    void encodesUntrustedValuesInHtmlTextNodes() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String result = renderer.renderHtml("<p>${untrusted}</p>",
                    new RenderingContext(Map.of("untrusted", "<img src=x onerror=alert(1)>&\"")));
            assertEquals("<p>&lt;img src=x onerror=alert(1)&gt;&amp;\"</p>", result);
        }
    }

    @Test
    void encodesUntrustedValuesInQuotedAttributes() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String result = renderer.renderHtml("<div title=\"${untrusted}\">content</div>",
                    new RenderingContext(Map.of("untrusted", "x\" autofocus onfocus=\"alert(1)")));
            assertEquals("<div title=\"x&quot; autofocus onfocus=&quot;alert(1)\">content</div>", result);
        }
    }

    @Test
    void validatesUntrustedValuesInUrlAttributes() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertEquals("<a href=\"https://example.test/path?a=1&amp;b=2\">open</a>",
                    renderer.renderHtml("<a href=\"${untrustedUrl}\">open</a>",
                            new RenderingContext(Map.of("untrustedUrl", "https://example.test/path?a=1&b=2"))));
            assertThrows(IllegalArgumentException.class,
                    () -> renderer.renderHtml("<a href=\"${untrustedUrl}\">open</a>",
                            new RenderingContext(Map.of("untrustedUrl", "javascript:alert(1)"))));
        }
    }

    @Test
    void encodesUntrustedValuesInsideSelectedConditionalSections() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (show)\n<p title=\"${untrusted}\">${untrusted}</p>\n$$else\n<p>hidden</p>\n$$endif";
            String result = renderer.renderHtml(template,
                    new RenderingContext(Map.of("show", true, "untrusted", "<script>alert(1)</script>\"")));
            assertEquals("<p title=\"&lt;script&gt;alert(1)&lt;/script&gt;&quot;\">"
                    + "&lt;script&gt;alert(1)&lt;/script&gt;\"</p>\n", result);
        }
    }

    @Test
    void validatesUrlContextInsideSelectedConditionalSections() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (show)\n<a href=\"${target}\">open</a>\n$$endif";
            assertThrows(IllegalArgumentException.class,
                    () -> renderer.renderHtml(template,
                            new RenderingContext(Map.of("show", true, "target", "data:text/html,unsafe"))));
        }
    }
}
