package org.xplore.bluesky.poc.notification.rendering;

/** Raised when a template exceeds its configured aggregate iteration budget. */
public final class TemplateIterationLimitException extends RuntimeException {
    public TemplateIterationLimitException(int maximum) {
        super("Template iteration count exceeds configured maximum of " + maximum);
    }
}
