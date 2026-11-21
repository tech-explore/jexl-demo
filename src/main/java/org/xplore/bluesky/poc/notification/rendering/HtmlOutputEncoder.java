package org.xplore.bluesky.poc.notification.rendering;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Context-sensitive encoder for the deliberately limited HTML template contract. */
final class HtmlOutputEncoder {
    private static final Pattern ATTRIBUTE_VALUE = Pattern.compile("(?is)([a-z_:][a-z0-9_.:-]*)\\s*=\\s*([\\\"'])[^\\\"']*$");
    private static final Set<String> URL_ATTRIBUTES = Set.of("href", "src", "action", "formaction", "xlink:href");

    enum Context { TEXT, ATTRIBUTE, URL_ATTRIBUTE }

    private HtmlOutputEncoder() { }

    static Context detect(String literalPrefix) {
        String lower = literalPrefix.toLowerCase(Locale.ROOT);
        int scriptOpen = lower.lastIndexOf("<script");
        int scriptClose = lower.lastIndexOf("</script");
        int styleOpen = lower.lastIndexOf("<style");
        int styleClose = lower.lastIndexOf("</style");
        if (scriptOpen > scriptClose || styleOpen > styleClose) {
            throw new IllegalArgumentException("Dynamic expressions are not supported in script or style content");
        }
        int commentOpen = lower.lastIndexOf("<!--");
        int commentClose = lower.lastIndexOf("-->");
        if (commentOpen > commentClose) {
            throw new IllegalArgumentException("Dynamic expressions are not supported in HTML comments");
        }

        int tagStart = literalPrefix.lastIndexOf('<');
        int tagEnd = literalPrefix.lastIndexOf('>');
        if (tagStart <= tagEnd) return Context.TEXT;
        String openTag = literalPrefix.substring(tagStart);
        Matcher matcher = ATTRIBUTE_VALUE.matcher(openTag);
        if (!matcher.find()) {
            throw new IllegalArgumentException("HTML expressions are supported only in text nodes or quoted attribute values");
        }
        String attribute = matcher.group(1).toLowerCase(Locale.ROOT);
        if (attribute.startsWith("on") || attribute.equals("style")) {
            throw new IllegalArgumentException("Dynamic expressions are not supported in event-handler or style attributes");
        }
        char quote = matcher.group(2).charAt(0);
        if (openTag.indexOf(quote, matcher.start(2) + 1) >= 0) {
            throw new IllegalArgumentException("Malformed or unsupported HTML attribute interpolation context");
        }
        return URL_ATTRIBUTES.contains(attribute) ? Context.URL_ATTRIBUTE : Context.ATTRIBUTE;
    }

    static String encode(String value, Context context) {
        if (context == Context.URL_ATTRIBUTE) validateUrl(value);
        return switch (context) {
            case TEXT -> value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
            case ATTRIBUTE, URL_ATTRIBUTE -> value.replace("&", "&amp;").replace("<", "&lt;")
                    .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#x27;")
                    .replace("`", "&#x60;");
        };
    }

    private static void validateUrl(String value) {
        String candidate = value.strip();
        if (candidate.isEmpty() || candidate.chars().anyMatch(c -> c <= 0x20 || c == 0x7f)) {
            throw new IllegalArgumentException("URL attribute value is empty or contains whitespace/control characters");
        }
        try {
            URI uri = new URI(candidate);
            String scheme = uri.getScheme();
            if (scheme != null && !Set.of("http", "https", "mailto").contains(scheme.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("URL scheme is not permitted");
            }
            if (candidate.startsWith("//")) throw new IllegalArgumentException("Protocol-relative URLs are not supported");
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("URL attribute value is invalid", exception);
        }
    }
}
