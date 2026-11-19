package org.xplore.bluesky.poc.notification.rendering;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayDeque;
import java.util.Deque;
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
            // JXLT uses $$end as the closing directive; expose the clearer $$endif
            // spelling in the PoC template language and normalize after validation.
            template = jxltEngine.createTemplate(null, normalizeConditionalDirectives(templateSource));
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


    private String normalizeConditionalDirectives(String source) {
        // JXLT template lines beginning with "$$" are JEXL script statements.
        // Translate the PoC's structured directives into ordinary JEXL block syntax:
        //   $$if (condition) -> $$ if (condition) {
        //   $$else           -> $$ } else {
        //   $$endif          -> $$ }
        // This supports nesting without relying on non-existent JXLT end/endif tokens.
        StringBuilder normalized = new StringBuilder(source.length() + 32);
        String[] lines = source.split("(?<=\\n)", -1);
        for (String lineWithEnding : lines) {
            String line = lineWithEnding;
            String ending = "";
            if (line.endsWith("\r\n")) {
                line = line.substring(0, line.length() - 2);
                ending = "\r\n";
            } else if (line.endsWith("\n") || line.endsWith("\r")) {
                ending = line.substring(line.length() - 1);
                line = line.substring(0, line.length() - 1);
            }
            String directive = line.stripLeading();
            String indentation = line.substring(0, line.length() - directive.length());
            if (directive.startsWith("$$if ")) {
                String condition = directive.substring("$$if ".length()).trim();
                normalized.append(indentation).append("$$ if ").append(condition).append(" {");
            } else if (directive.equals("$$else")) {
                normalized.append(indentation).append("$$ } else {");
            } else if (directive.equals("$$endif")) {
                normalized.append(indentation).append("$$ }");
            } else {
                normalized.append(line);
            }
            normalized.append(ending);
        }
        return normalized.toString();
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

        validateConditionalDirectives(source);
    }


    /** Validates the deliberately small T03 directive language before JXLT compiles it. */
    private void validateConditionalDirectives(String source) {
        Deque<Boolean> conditionalStack = new ArrayDeque<>();
        String[] lines = source.split("\\R", -1);
        for (String line : lines) {
            String directive = line.stripLeading();
            if (!directive.startsWith("$$")) continue;
            String command = directive.substring(2).trim();
            if (command.startsWith("if")) {
                String condition = extractIfCondition(command);
                validateEmbeddedExpression(condition);
                conditionalStack.push(Boolean.FALSE);
            } else if (command.equals("else")) {
                if (conditionalStack.isEmpty() || conditionalStack.peek()) {
                    throw invalidDirective("Unexpected or duplicate else directive");
                }
                conditionalStack.pop();
                conditionalStack.push(Boolean.TRUE);
            } else if (command.equals("endif")) {
                if (conditionalStack.isEmpty()) throw invalidDirective("Unexpected endif directive");
                conditionalStack.pop();
            } else {
                throw invalidDirective("Unsupported template directive");
            }
        }
        if (!conditionalStack.isEmpty()) throw invalidDirective("Conditional directive is not terminated");
    }

    private String extractIfCondition(String command) {
        if (!command.startsWith("if") || command.length() < 4 || !Character.isWhitespace(command.charAt(2))) {
            throw invalidDirective("Malformed if directive");
        }
        String remainder = command.substring(3).trim();
        if (remainder.length() < 2 || remainder.charAt(0) != '(' || remainder.charAt(remainder.length() - 1) != ')') {
            throw invalidDirective("Malformed if condition");
        }
        String expression = remainder.substring(1, remainder.length() - 1).trim();
        if (expression.isEmpty()) throw invalidDirective("If condition must not be empty");
        return expression;
    }

    private void validateEmbeddedExpression(String expression) {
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
    }

    private static ExpressionValidationException invalidDirective(String message) {
        return new ExpressionValidationException("JXLT_DIRECTIVE_INVALID", message);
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
