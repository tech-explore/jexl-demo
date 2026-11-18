package org.xplore.bluesky.poc.jexl.resource;

import java.util.Objects;

/**
 * Conservative lexical guard applied before JEXL compilation.
 * It bounds source nesting, token count and operator count; it is not a JEXL AST
 * cost model and does not establish a CPU-time or memory ceiling.
 */
public final class ExpressionComplexityValidator {
    private final ResourceControlConfig config;

    public ExpressionComplexityValidator(ResourceControlConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    public void validate(String source) {
        Objects.requireNonNull(source, "source");
        int depth = 0;
        int maxDepth = 0;
        int tokens = 0;
        int operators = 0;
        char quote = 0;
        boolean escaped = false;
        for (int i = 0; i < source.length();) {
            char c = source.charAt(i);
            if (quote != 0) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == quote) {
                    quote = 0;
                }
                i++;
                continue;
            }
            if (c == '\'' || c == '"') {
                quote = c;
                tokens++;
                i++;
            } else if (Character.isWhitespace(c)) {
                i++;
            } else if (Character.isJavaIdentifierStart(c) || Character.isDigit(c)) {
                tokens++;
                i++;
                while (i < source.length()) {
                    char next = source.charAt(i);
                    if (Character.isJavaIdentifierPart(next) || next == '.') {
                        i++;
                    } else {
                        break;
                    }
                }
            } else if (c == '(' || c == '[' || c == '{') {
                tokens++;
                depth++;
                maxDepth = Math.max(maxDepth, depth);
                i++;
            } else if (c == ')' || c == ']' || c == '}') {
                tokens++;
                depth--;
                if (depth < 0) {
                    throw new IllegalArgumentException("Expression has unbalanced closing delimiters");
                }
                i++;
            } else if (isOperatorStart(c)) {
                tokens++;
                operators++;
                i++;
                while (i < source.length() && isOperatorContinuation(source.charAt(i))) {
                    i++;
                }
            } else {
                tokens++;
                i++;
            }
            enforce(tokens, operators, maxDepth);
        }
        if (quote != 0) {
            throw new IllegalArgumentException("Expression contains an unterminated string literal");
        }
        if (depth != 0) {
            throw new IllegalArgumentException("Expression has unbalanced delimiters");
        }
        enforce(tokens, operators, maxDepth);
    }

    private void enforce(int tokens, int operators, int depth) {
        if (depth > config.maxExpressionNestingDepth()) {
            throw new IllegalArgumentException("Expression nesting depth exceeds configured maximum of "
                    + config.maxExpressionNestingDepth());
        }
        if (tokens > config.maxExpressionTokens()) {
            throw new IllegalArgumentException("Expression token count exceeds configured maximum of "
                    + config.maxExpressionTokens());
        }
        if (operators > config.maxExpressionOperators()) {
            throw new IllegalArgumentException("Expression operator count exceeds configured maximum of "
                    + config.maxExpressionOperators());
        }
    }

    private static boolean isOperatorStart(char c) {
        return "+-*/%!?=<>:&|^~".indexOf(c) >= 0;
    }

    private static boolean isOperatorContinuation(char c) {
        return "+-*/%!?=<>:&|^~".indexOf(c) >= 0;
    }
}
