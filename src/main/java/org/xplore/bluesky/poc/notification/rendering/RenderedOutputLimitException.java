package org.xplore.bluesky.poc.notification.rendering;

/** Raised when the rendered template would exceed its configured character limit. */
public final class RenderedOutputLimitException extends IllegalArgumentException {
    public RenderedOutputLimitException(String message) {
        super(message);
    }
}
