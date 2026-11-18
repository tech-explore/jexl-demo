package org.xplore.bluesky.poc.notification.rendering;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

/** Immutable, bounded input boundary; arbitrary application objects are rejected. */
public final class RenderingContext {
    private final Map<String, Object> values;

    public RenderingContext(Map<String, ?> values) {
        this(values, ResourceControlConfig.DEFAULT);
    }

    public RenderingContext(Map<String, ?> values, ResourceControlConfig config) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(config, "config");
        if (values.size() > config.maxContextVariables()) {
            throw new IllegalArgumentException("Context variable count exceeds configured maximum of "
                    + config.maxContextVariables());
        }
        Map<String, Object> copy = new LinkedHashMap<>();
        values.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Rendering variable name must not be blank");
            }
            validateStringLength(key, config, "Context variable name");
            copy.put(key, freezeValue(value, config, 0));
        });
        this.values = Collections.unmodifiableMap(copy);
    }

    public Map<String, Object> values() { return values; }

    private static Object freezeValue(Object value, ResourceControlConfig config, int depth) {
        if (value == null || value instanceof Boolean || value instanceof Integer
                || value instanceof Long || value instanceof Double || value instanceof BigDecimal) return value;
        if (value instanceof String string) {
            validateStringLength(string, config, "Context string value");
            return string;
        }
        if (value instanceof java.util.List<?> list) {
            validateCollectionSize(list.size(), config);
            validateDepth(depth + 1, config);
            return list.stream().map(item -> freezeValue(item, config, depth + 1)).toList();
        }
        if (value instanceof Map<?, ?> map) {
            validateCollectionSize(map.size(), config);
            validateDepth(depth + 1, config);
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((key, item) -> {
                if (!(key instanceof String stringKey)) {
                    throw new IllegalArgumentException("Rendering map keys must be strings");
                }
                validateStringLength(stringKey, config, "Context map key");
                copy.put(stringKey, freezeValue(item, config, depth + 1));
            });
            return Collections.unmodifiableMap(copy);
        }
        throw new IllegalArgumentException("Unsupported rendering value type: " + value.getClass().getName());
    }

    private static void validateCollectionSize(int size, ResourceControlConfig config) {
        if (size > config.maxCollectionEntries()) {
            throw new IllegalArgumentException("Context collection size exceeds configured maximum of "
                    + config.maxCollectionEntries());
        }
    }

    private static void validateDepth(int depth, ResourceControlConfig config) {
        if (depth > config.maxContextNestingDepth()) {
            throw new IllegalArgumentException("Context nesting depth exceeds configured maximum of "
                    + config.maxContextNestingDepth());
        }
    }

    private static void validateStringLength(String value, ResourceControlConfig config, String label) {
        if (value.length() > config.maxContextStringLength()) {
            throw new IllegalArgumentException(label + " exceeds configured maximum of "
                    + config.maxContextStringLength() + " characters");
        }
    }
}
