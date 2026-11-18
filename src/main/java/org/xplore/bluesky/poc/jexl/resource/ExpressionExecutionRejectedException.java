package org.xplore.bluesky.poc.jexl.resource;

/** Fail-closed outcome when the bounded evaluation worker is unavailable. */
public final class ExpressionExecutionRejectedException extends RuntimeException {
    public ExpressionExecutionRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
