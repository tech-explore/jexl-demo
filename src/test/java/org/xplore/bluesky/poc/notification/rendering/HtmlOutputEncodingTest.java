package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class HtmlOutputEncodingTest {
    @Test void encodesHtmlTextSpecialCharactersAndQuotesWithoutEscapingTrustedMarkup() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String result = renderer.renderHtml("<p>${value}</p>",
                    new RenderingContext(Map.of("value", "<&> \"quoted\" 'text'")));
            assertEquals("<p>&lt;&amp;&gt; \"quoted\" 'text'</p>", result);
        }
    }

    @Test void encodesMarkupAndScriptLikeDynamicValuesAsText() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String result = renderer.renderHtml("<div>${value}</div>",
                    new RenderingContext(Map.of("value", "<script>alert(1)</script>")));
            assertEquals("<div>&lt;script&gt;alert(1)&lt;/script&gt;</div>", result);
        }
    }

    @Test void encodesQuotedAttributeValues() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String result = renderer.renderHtml("<div title=\"${value}\">x</div>",
                    new RenderingContext(Map.of("value", "\" onmouseover='alert(1)")));
            assertEquals("<div title=\"&quot; onmouseover=&#x27;alert(1)\">x</div>", result);
        }
    }

    @Test void rejectsDynamicExpressionsInUnquotedAttributesAndScriptContexts() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(IllegalArgumentException.class, () -> renderer.renderHtml("<div title=${value}></div>",
                    new RenderingContext(Map.of("value", "x"))));
            assertThrows(IllegalArgumentException.class, () -> renderer.renderHtml("<script>const x='${value}';</script>",
                    new RenderingContext(Map.of("value", "x"))));
        }
    }

    @Test void validatesUrlSchemesBeforeAttributeEncoding() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertEquals("<a href=\"https://example.test/a?x=1&amp;y=2\">open</a>",
                    renderer.renderHtml("<a href=\"${url}\">open</a>",
                            new RenderingContext(Map.of("url", "https://example.test/a?x=1&y=2"))));
            assertThrows(IllegalArgumentException.class, () -> renderer.renderHtml("<a href=\"${url}\">open</a>",
                    new RenderingContext(Map.of("url", "javascript:alert(1)"))));
            assertThrows(IllegalArgumentException.class, () -> renderer.renderHtml("<a href=\"${url}\">open</a>",
                    new RenderingContext(Map.of("url", "data:text/html,hello"))));
        }
    }

    @Test void originalRenderMethodRetainsPlainTextCompatibility() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertEquals("<b><unsafe></b>", renderer.render("<b>${value}</b>",
                    new RenderingContext(Map.of("value", "<unsafe>"))));
        }
    }
}
