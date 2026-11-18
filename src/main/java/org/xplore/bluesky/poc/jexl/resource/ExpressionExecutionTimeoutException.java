package org.xplore.bluesky.poc.jexl.resource;

/** Controlled outcome when an expression exceeds its configured caller deadline. */
public final class ExpressionExecutionTimeoutException extends RuntimeException {
    public ExpressionExecutionTimeoutException(String message) {
        super(message);
    }
}
