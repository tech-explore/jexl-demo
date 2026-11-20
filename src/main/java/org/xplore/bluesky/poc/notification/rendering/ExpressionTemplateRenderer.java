package org.xplore.bluesky.poc.notification.rendering;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Deque;
import java.util.Objects;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.jexl3.JexlContext;
import org.apache.commons.jexl3.JexlExpression;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.MapContext;
import org.xplore.bluesky.poc.jexl.resource.BoundedExpressionExecutor;
import org.xplore.bluesky.poc.jexl.resource.ExpressionComplexityValidator;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

/** JXLT-backed renderer for static text and dynamic expressions. */
@Slf4j
public final class ExpressionTemplateRenderer implements AutoCloseable {
    private final JexlEngine jexlEngine;
    private final ResourceControlConfig resourceControlConfig;
    private final BoundedExpressionExecutor executionExecutor;
    private final ExpressionComplexityValidator complexityValidator;

    public ExpressionTemplateRenderer(JexlEngine engine) {
        this(engine, ResourceControlConfig.DEFAULT);
    }

    public ExpressionTemplateRenderer(JexlEngine engine, ResourceControlConfig resourceControlConfig) {
        Objects.requireNonNull(engine, "engine");
        this.resourceControlConfig = Objects.requireNonNull(resourceControlConfig, "resourceControlConfig");
        this.jexlEngine = engine;
        this.complexityValidator = new ExpressionComplexityValidator(resourceControlConfig);
        this.executionExecutor = new BoundedExpressionExecutor(resourceControlConfig.maxConcurrentEvaluations());
    }

    /** Compiles and renders plain text using the original, backward-compatible rendering contract. */
    public String render(String templateSource, RenderingContext renderingContext) {
        return renderInternal(templateSource, renderingContext, false);
    }

    /**
     * Renders plain text without HTML interpretation or escaping. The caller must publish or
     * transport the result as text/plain (with an explicit charset) when it is displayed by a client.
     */
    public String renderPlainText(String templateSource, RenderingContext renderingContext) {
        return renderInternal(templateSource, renderingContext, false);
    }

    /** Renders HTML while encoding every dynamic interpolation for its detected HTML context. */
    public String renderHtml(String templateSource, RenderingContext renderingContext) {
        return renderInternal(templateSource, renderingContext, true);
    }

    private String renderInternal(String templateSource, RenderingContext renderingContext, boolean htmlOutput) {
        Objects.requireNonNull(templateSource, "templateSource");
        Objects.requireNonNull(renderingContext, "renderingContext");
        validateTemplateSource(templateSource);
        TemplateParser parser = new TemplateParser(templateSource);
        List<Node> nodes = parser.parse();

        String evaluationId = UUID.randomUUID().toString();
        long startedAtNanos = System.nanoTime();
        log.debug("Template render accepted; evaluationId={}, templateLength={}, contextVariableCount={}",
                evaluationId, templateSource.length(), renderingContext.values().size());
        String rendered = executionExecutor.execute(() -> {
            Map<String, Object> context = new java.util.LinkedHashMap<>(renderingContext.values());
            BoundedOutputWriter writer = new BoundedOutputWriter(resourceControlConfig.maxRenderedOutputLength());
            RenderState state = new RenderState(htmlOutput);
            renderNodes(nodes, context, writer, state);
            return writer.toString();
        }, resourceControlConfig.executionTimeout());
        log.debug("Template render completed; evaluationId={}, durationMs={}, outputLength={}",
                evaluationId, (System.nanoTime() - startedAtNanos) / 1_000_000, rendered.length());
        return rendered;
    }

    private void renderNodes(List<Node> nodes, Map<String, Object> context, Writer writer, RenderState state)
            throws IOException {
        for (Node node : nodes) {
            if (node instanceof TextNode text) {
                renderText(text.value(), context, writer, state);
            } else if (node instanceof IfNode conditional) {
                Object result = evaluate(conditional.condition(), context);
                if (!(result instanceof Boolean condition)) {
                    throw new IllegalArgumentException("Conditional expression must evaluate to boolean");
                }
                renderNodes(condition ? conditional.whenTrue() : conditional.whenFalse(),
                        new java.util.LinkedHashMap<>(context), writer, state);
            } else if (node instanceof ForNode loop) {
                Object collection = evaluate(loop.collectionExpression(), context);
                if (!(collection instanceof Iterable<?> iterable)) {
                    throw new IllegalArgumentException("Iteration expression must resolve to a collection");
                }
                for (Object item : iterable) {
                    if (++state.iterations > resourceControlConfig.maxTemplateIterations()) {
                        throw new TemplateIterationLimitException(resourceControlConfig.maxTemplateIterations());
                    }
                    Map<String, Object> child = new java.util.LinkedHashMap<>(context);
                    child.put(loop.variable(), item);
                    renderNodes(loop.body(), child, writer, state);
                }
            }
        }
    }

    private void renderText(String source, Map<String, Object> context, Writer writer, RenderState state) throws IOException {
        int cursor = 0;
        while (cursor < source.length()) {
            int start = findExpressionStart(source, cursor);
            if (start < 0) { writeLiteral(source.substring(cursor), writer, state); return; }
            writeLiteral(source.substring(cursor, start), writer, state);
            int end = findExpressionEnd(source, start + 2);
            if (end < 0) throw new ExpressionValidationException("JXLT_TEMPLATE_INVALID", "Template expression is not terminated");
            Object value = evaluate(source.substring(start + 2, end), context);
            if (value == null) throw new IllegalArgumentException("Template expression evaluated to null");
            String renderedValue = String.valueOf(value);
            if (state.htmlOutput) {
                HtmlOutputEncoder.Context outputContext = HtmlOutputEncoder.detect(state.literalOutput.toString());
                renderedValue = HtmlOutputEncoder.encode(renderedValue, outputContext);
            }
            writer.write(renderedValue);
            cursor = end + 1;
        }
    }

    private static void writeLiteral(String value, Writer writer, RenderState state) throws IOException {
        writer.write(value);
        if (state.htmlOutput) state.literalOutput.append(value);
    }

    private Object evaluate(String source, Map<String, Object> values) {
        try {
            JexlExpression expression = jexlEngine.createExpression(source);
            JexlContext context = new MapContext();
            values.forEach(context::set);
            return expression.evaluate(context);
        } catch (RuntimeException exception) {
            throw exception;
        }
    }

    private final class TemplateParser {
        private final String[] lines;
        private int index;
        private TemplateParser(String source) { this.lines = source.split("(?<=\\n)", -1); }
        private List<Node> parse() {
            ParseResult result = parseBlock(false);
            if (result.terminator() != null) throw invalidDirective("Unexpected template terminator");
            return result.nodes();
        }
        private ParseResult parseBlock(boolean nested) {
            List<Node> nodes = new java.util.ArrayList<>();
            while (index < lines.length) {
                String raw = lines[index++];
                String line = raw;
                String ending = "";
                if (line.endsWith("\r\n")) { line=line.substring(0,line.length()-2); ending="\r\n"; }
                else if (line.endsWith("\n") || line.endsWith("\r")) { ending=line.substring(line.length()-1); line=line.substring(0,line.length()-1); }
                String directive = line.stripLeading();
                if (!directive.startsWith("$$")) { nodes.add(new TextNode(raw)); continue; }
                String command = directive.substring(2).trim();
                if (command.equals("else") || command.equals("endif") || command.equals("endfor")) {
                    return new ParseResult(nodes, command);
                }
                if (command.startsWith("if ")) {
                    String condition = extractIfCondition(command);
                    ParseResult yes = parseBlock(true);
                    List<Node> no = List.of();
                    if ("else".equals(yes.terminator())) {
                        ParseResult otherwise = parseBlock(true);
                        if (!"endif".equals(otherwise.terminator())) throw invalidDirective("If directive is not terminated");
                        no = otherwise.nodes();
                    } else if (!"endif".equals(yes.terminator())) throw invalidDirective("If directive is not terminated");
                    nodes.add(new IfNode(condition, yes.nodes(), no));
                } else if (command.startsWith("for ")) {
                    String loop = command.substring(4).trim();
                    LoopDeclaration declaration = parseLoop(loop);
                    ParseResult body = parseBlock(true);
                    if (!"endfor".equals(body.terminator())) throw invalidDirective("For directive is not terminated");
                    nodes.add(new ForNode(declaration.variable(), declaration.expression(), body.nodes()));
                } else throw invalidDirective("Unsupported template directive");
            }
            return new ParseResult(nodes, null);
        }
        private LoopDeclaration parseLoop(String loop) {
            if (loop.length()<8 || loop.charAt(0)!='(' || loop.charAt(loop.length()-1)!=')') throw invalidDirective("Malformed for directive");
            String declaration=loop.substring(1,loop.length()-1).trim();
            int colon=declaration.indexOf(':');
            if (colon<0 || declaration.indexOf(':',colon+1)>=0) throw invalidDirective("Malformed for directive");
            String variable=declaration.substring(0,colon).trim();
            if (variable.startsWith("var ")) variable=variable.substring(4).trim();
            String expression=declaration.substring(colon+1).trim();
            if (!variable.matches("[A-Za-z_][A-Za-z0-9_]*") || expression.isEmpty()) throw invalidDirective("Malformed for directive");
            return new LoopDeclaration(variable,expression);
        }
    }

    private sealed interface Node permits TextNode, IfNode, ForNode { }
    private record TextNode(String value) implements Node { }
    private record IfNode(String condition, List<Node> whenTrue, List<Node> whenFalse) implements Node { }
    private record ForNode(String variable, String collectionExpression, List<Node> body) implements Node { }
    private record ParseResult(List<Node> nodes, String terminator) { }
    private record LoopDeclaration(String variable, String expression) { }
    private static final class RenderState {
        private final boolean htmlOutput;
        private final StringBuilder literalOutput = new StringBuilder();
        private int iterations;
        private RenderState(boolean htmlOutput) { this.htmlOutput = htmlOutput; }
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
            validateEmbeddedExpression(expression);
            cursor = expressionEnd + 1;
        }

        validateConditionalDirectives(source);
    }


    /** Validates the deliberately small conditional/iteration directive language before compilation. */
    private void validateConditionalDirectives(String source) {
        Deque<DirectiveFrame> stack = new ArrayDeque<>();
        String[] lines = source.split("\\R", -1);
        for (String line : lines) {
            String directive = line.stripLeading();
            if (!directive.startsWith("$$")) continue;
            String command = directive.substring(2).trim();
            if (command.startsWith("if")) {
                String condition = extractIfCondition(command);
                validateEmbeddedExpression(condition);
                stack.push(new DirectiveFrame(DirectiveType.IF, false));
            } else if (command.equals("else")) {
                if (stack.isEmpty() || stack.peek().type() != DirectiveType.IF || stack.peek().elseSeen()) {
                    throw invalidDirective("Unexpected or duplicate else directive");
                }
                stack.pop();
                stack.push(new DirectiveFrame(DirectiveType.IF, true));
            } else if (command.equals("endif")) {
                if (stack.isEmpty() || stack.peek().type() != DirectiveType.IF) {
                    throw invalidDirective("Unexpected endif directive");
                }
                stack.pop();
            } else if (command.startsWith("for ")) {
                String loop = command.substring(4).trim();
                validateForDirective(loop);
                stack.push(new DirectiveFrame(DirectiveType.FOR, false));
            } else if (command.equals("endfor")) {
                if (stack.isEmpty() || stack.peek().type() != DirectiveType.FOR) {
                    throw invalidDirective("Unexpected endfor directive");
                }
                stack.pop();
            } else {
                throw invalidDirective("Unsupported template directive");
            }
        }
        if (!stack.isEmpty()) throw invalidDirective("Conditional or iteration directive is not terminated");
    }

    private void validateForDirective(String loop) {
        // Deliberately support only: $$for (var item : collectionExpression)
        if (loop.length() < 8 || loop.charAt(0) != '(' || loop.charAt(loop.length() - 1) != ')') {
            throw invalidDirective("Malformed for directive");
        }
        String declaration = loop.substring(1, loop.length() - 1).trim();
        int separator = declaration.indexOf(':');
        if (separator < 0 || declaration.indexOf(':', separator + 1) >= 0) {
            throw invalidDirective("For directive must use 'variable : collection'");
        }
        String variableDeclaration = declaration.substring(0, separator).trim();
        String variable = variableDeclaration.startsWith("var ")
                ? variableDeclaration.substring(4).trim()
                : variableDeclaration;
        String expression = declaration.substring(separator + 1).trim();
        if (!variable.matches("[A-Za-z_][A-Za-z0-9_]*") || expression.isEmpty()) {
            throw invalidDirective("Malformed for directive");
        }
        validateEmbeddedExpression(expression);
    }

    private enum DirectiveType { IF, FOR }
    private record DirectiveFrame(DirectiveType type, boolean elseSeen) { }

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
        try {
            jexlEngine.createExpression(expression);
        } catch (JexlException exception) {
            throw new ExpressionValidationException("JEXL_SYNTAX_INVALID", "Expression syntax is invalid");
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
