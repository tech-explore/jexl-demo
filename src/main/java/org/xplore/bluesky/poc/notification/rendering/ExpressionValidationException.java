package org.xplore.bluesky.poc.notification.rendering;

/** Safe validation failure; deliberately excludes source text and parser internals. */
public final class ExpressionValidationException extends IllegalArgumentException {
    private final String code;
    public ExpressionValidationException(String code, String message) { super(message); this.code = code; }
    public String code() { return code; }
}
