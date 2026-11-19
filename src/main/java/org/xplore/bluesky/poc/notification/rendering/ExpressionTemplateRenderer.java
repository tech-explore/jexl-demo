package org.xplore.bluesky.poc.notification.rendering;

import java.io.IOException;
import java.io.Writer;
import java.util.Objects;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.jexl3.JexlContext;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JxltEngine;
import org.apache.commons.jexl3.MapContext;
import org.xplore.bluesky.poc.jexl.resource.BoundedExpressionExecutor;
import org.xplore.bluesky.poc.jexl.resource.ExpressionComplexityValidator;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

/** JXLT-backed renderer for static text and dynamic expressions. */
@Slf4j
public final class ExpressionTemplateRenderer implements AutoCloseable {
    private final JxltEngine jxltEngine;
    private final ResourceControlConfig resourceControlConfig;
    private final BoundedExpressionExecutor executionExecutor;
    private final ExpressionComplexityValidator complexityValidator;

    public ExpressionTemplateRenderer(JexlEngine engine) {
        this(engine, ResourceControlConfig.DEFAULT);
    }

    public ExpressionTemplateRenderer(JexlEngine engine, ResourceControlConfig resourceControlConfig) {
        Objects.requireNonNull(engine, "engine");
        this.resourceControlConfig = Objects.requireNonNull(resourceControlConfig, "resourceControlConfig");
        this.jxltEngine = engine.createJxltEngine();
        this.complexityValidator = new ExpressionComplexityValidator(resourceControlConfig);
        this.executionExecutor = new BoundedExpressionExecutor(resourceControlConfig.maxConcurrentEvaluations());
    }

    /** Compiles and renders one template using a fresh, isolated JEXL context. */
    public String render(String templateSource, RenderingContext renderingContext) {
        Objects.requireNonNull(templateSource, "templateSource");
        Objects.requireNonNull(renderingContext, "renderingContext");
        validateTemplateSource(templateSource);
        final JxltEngine.Template template;
        try {
            template = jxltEngine.createTemplate(null, templateSource);
        } catch (RuntimeException exception) {
            throw new ExpressionValidationException("JXLT_TEMPLATE_INVALID", "Template syntax is invalid");
        }

        String evaluationId = UUID.randomUUID().toString();
        long startedAtNanos = System.nanoTime();
        log.debug("JXLT render accepted; evaluationId={}, templateLength={}, contextVariableCount={}",
                evaluationId, templateSource.length(), renderingContext.values().size());
        String rendered = executionExecutor.execute(() -> {
            JexlContext context = new MapContext();
            renderingContext.values().forEach(context::set);
            BoundedOutputWriter writer = new BoundedOutputWriter(resourceControlConfig.maxRenderedOutputLength());
            try {
                template.evaluate(context, writer);
            } catch (JxltEngine.Exception exception) {
                RenderedOutputLimitException outputLimit = findCause(exception, RenderedOutputLimitException.class);
                if (outputLimit != null) throw outputLimit;
                throw exception;
            }
            return writer.toString();
        }, resourceControlConfig.executionTimeout());
        log.debug("JXLT render completed; evaluationId={}, durationMs={}, outputLength={}",
                evaluationId, (System.nanoTime() - startedAtNanos) / 1_000_000, rendered.length());
        return rendered;
    }

    private void validateTemplateSource(String source) {
        // Preserve the pre-JXLT contract: limits apply to each expression, not static text.
        int cursor = 0;
        while (cursor < source.length()) {
            int expressionStart = findExpressionStart(source, cursor);
            if (expressionStart < 0) break;
            int expressionEnd = findExpressionEnd(source, expressionStart + 2);
            if (expressionEnd < 0) {
                throw new ExpressionValidationException("JXLT_TEMPLATE_INVALID",
                        "Template expression is not terminated");
            }
            String expression = source.substring(expressionStart + 2, expressionEnd);
            if (expression.length() > resourceControlConfig.maxExpressionLength()) {
                throw new ExpressionValidationException("EXPRESSION_LENGTH_LIMIT",
                        "Expression source exceeds configured maximum of "
                                + resourceControlConfig.maxExpressionLength() + " characters");
            }
            try {
                complexityValidator.validate(expression);
            } catch (IllegalArgumentException exception) {
                throw new ExpressionValidationException("EXPRESSION_COMPLEXITY_LIMIT", exception.getMessage());
            }
            cursor = expressionEnd + 1;
        }

        // T02 deliberately supports interpolation only. Directives are enabled in T03/T04.
        for (String line : source.split("\\R", -1)) {
            if (line.stripLeading().startsWith("$$")) {
                throw new ExpressionValidationException("TEMPLATE_DIRECTIVE_NOT_YET_SUPPORTED",
                        "Template directives are not supported by this rendering stage");
            }
        }
    }

    private static int findExpressionStart(String source, int from) {
        int dollar = source.indexOf("${", from);
        int hash = source.indexOf("#{", from);
        if (dollar < 0) return hash;
        if (hash < 0) return dollar;
        return Math.min(dollar, hash);
    }

    private static int findExpressionEnd(String source, int from) {
        int depth = 0;
        char quote = 0;
        boolean escaped = false;
        for (int i = from; i < source.length(); i++) {
            char c = source.charAt(i);
            if (quote != 0) {
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == quote) quote = 0;
                continue;
            }
            if (c == '\'' || c == '"') quote = c;
            else if (c == '(' || c == '[' || c == '{') depth++;
            else if (c == ')' || c == ']') depth--;
            else if (c == '}' && depth == 0) return i;
            else if (c == '}') depth--;
        }
        return -1;
    }

    private static <T extends Throwable> T findCause(Throwable failure, Class<T> type) {
        Throwable current = failure;
        while (current != null) {
            if (type.isInstance(current)) return type.cast(current);
            current = current.getCause();
        }
        return null;
    }

    @Override
    public void close() {
        log.debug("Closing JXLT template renderer");
        executionExecutor.close();
    }

    private static final class BoundedOutputWriter extends Writer {
        private final int maximumLength;
        private final StringBuilder output = new StringBuilder();

        private BoundedOutputWriter(int maximumLength) {
            this.maximumLength = maximumLength;
        }

        @Override
        public void write(char[] buffer, int offset, int length) {
            Objects.checkFromIndexSize(offset, length, buffer.length);
            append(new String(buffer, offset, length));
        }

        @Override
        public void write(int character) {
            if (output.length() >= maximumLength) reject();
            output.append((char) character);
        }

        @Override
        public void write(String value, int offset, int length) {
            Objects.requireNonNull(value, "value");
            Objects.checkFromIndexSize(offset, length, value.length());
            append(value.substring(offset, offset + length));
        }

        private void append(String value) {
            if (value.length() > maximumLength - output.length()) reject();
            output.append(value);
        }

        private void reject() {
            throw new RenderedOutputLimitException(
                    "Rendered output exceeds configured maximum of " + maximumLength + " characters");
        }

        @Override public void flush() { }
        @Override public void close() { }
        @Override public String toString() { return output.toString(); }
    }
}
