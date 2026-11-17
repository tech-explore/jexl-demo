package org.xplore.bluesky.poc.notification.rendering;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.jexl3.JexlContext;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.MapContext;

/** Minimal ${expression} harness; not a production template language. */
public final class ExpressionTemplateRenderer {
    private static final Pattern EXPRESSION = Pattern.compile("\\$\\{([^{}]+)}");
    private final JexlEngine engine;

    public ExpressionTemplateRenderer(JexlEngine engine) {
        this.engine = Objects.requireNonNull(engine, "engine");
    }

    public String render(String template, RenderingContext renderingContext) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(renderingContext, "renderingContext");
        Matcher matcher = EXPRESSION.matcher(template);
        StringBuffer output = new StringBuffer();
        JexlContext context = new MapContext();
        renderingContext.values().forEach(context::set);
        while (matcher.find()) {
            Object value = engine.createExpression(matcher.group(1)).evaluate(context);
            matcher.appendReplacement(output, Matcher.quoteReplacement(value == null ? "" : String.valueOf(value)));
        }
        matcher.appendTail(output);
        return output.toString();
    }
}
