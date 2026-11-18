package org.xplore.bluesky.poc.notification.rendering;

import java.util.Objects;
import java.util.regex.Pattern;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.jexl3.JexlContext;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.MapContext;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.jexl.resource.BoundedExpressionExecutor;
import org.xplore.bluesky.poc.jexl.resource.ExpressionComplexityValidator;

/** Minimal ${expression} harness; not a production template language. */
@Slf4j
public final class ExpressionTemplateRenderer implements AutoCloseable {
    private static final Pattern EXPRESSION = Pattern.compile("\\$\\{([^{}]+)}");
    private final JexlEngine engine;
    private final ResourceControlConfig resourceControlConfig;
    private final ExpressionComplexityValidator complexityValidator;
    private final BoundedExpressionExecutor executionExecutor;

    public ExpressionTemplateRenderer(JexlEngine engine) {
        this(engine, ResourceControlConfig.DEFAULT);
    }

    public ExpressionTemplateRenderer(JexlEngine engine, ResourceControlConfig resourceControlConfig) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.resourceControlConfig = Objects.requireNonNull(resourceControlConfig, "resourceControlConfig");
        this.complexityValidator = new ExpressionComplexityValidator(resourceControlConfig);
        this.executionExecutor = new BoundedExpressionExecutor(
                resourceControlConfig.maxConcurrentEvaluations());
    }

    public String render(String template, RenderingContext renderingContext) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(renderingContext, "renderingContext");
        String evaluationId = UUID.randomUUID().toString();
        long startedAtNanos = System.nanoTime();
        log.debug("JEXL render accepted; evaluationId={}, templateLength={}, contextVariableCount={}",
                evaluationId, template.length(), renderingContext.values().size());
        var matcher = EXPRESSION.matcher(template);
        StringBuilder output = new StringBuilder(Math.min(template.length(),
                resourceControlConfig.maxRenderedOutputLength()));
        JexlContext context = new MapContext();
        renderingContext.values().forEach(context::set);
        int cursor = 0;
        while (matcher.find()) {
            appendWithinLimit(output, template.substring(cursor, matcher.start()));
            String expressionSource = matcher.group(1);
            if (expressionSource.length() > resourceControlConfig.maxExpressionLength()) {
                log.warn("JEXL expression rejected; evaluationId={}, reason=source_length_limit", evaluationId);
                throw new IllegalArgumentException("Expression source exceeds configured maximum of "
                        + resourceControlConfig.maxExpressionLength() + " characters");
            }
            try {
                complexityValidator.validate(expressionSource);
            } catch (IllegalArgumentException exception) {
                log.warn("JEXL expression rejected; evaluationId={}, reason=complexity_validation", evaluationId);
                throw exception;
            }
            Object value = executionExecutor.execute(
                    () -> engine.createExpression(expressionSource).evaluate(context),
                    resourceControlConfig.executionTimeout());
            appendWithinLimit(output, value == null ? "" : String.valueOf(value));
            cursor = matcher.end();
        }
        appendWithinLimit(output, template.substring(cursor));
        log.debug("JEXL render completed; evaluationId={}, durationMs={}, outputLength={}",
                evaluationId, (System.nanoTime() - startedAtNanos) / 1_000_000, output.length());
        return output.toString();
    }

    private void appendWithinLimit(StringBuilder output, String value) {
        int remaining = resourceControlConfig.maxRenderedOutputLength() - output.length();
        if (value.length() > remaining) {
            log.warn("JEXL rendered output rejected; reason=output_length_limit, currentLength={}, attemptedAppendLength={}",
                    output.length(), value.length());
            throw new RenderedOutputLimitException("Rendered output exceeds configured maximum of "
                    + resourceControlConfig.maxRenderedOutputLength() + " characters");
        }
        output.append(value);
    }

    @Override
    public void close() {
        log.debug("Closing JEXL expression renderer");
        executionExecutor.close();
    }
}
