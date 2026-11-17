package org.xplore.bluesky.poc.notification.rendering;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Immutable input boundary; arbitrary application objects are rejected. */
public final class RenderingContext {
    private final Map<String, Object> values;

    public RenderingContext(Map<String, ?> values) {
        Objects.requireNonNull(values, "values");
        Map<String, Object> copy = new LinkedHashMap<>();
        values.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Rendering variable name must not be blank");
            }
            copy.put(key, freezeValue(value));
        });
        this.values = Collections.unmodifiableMap(copy);
    }

    public Map<String, Object> values() { return values; }

    private static Object freezeValue(Object value) {
        if (value == null || value instanceof String || value instanceof Boolean
                || value instanceof Integer || value instanceof Long
                || value instanceof Double || value instanceof BigDecimal) return value;
        if (value instanceof java.util.List<?> list) {
            return list.stream().map(RenderingContext::freezeValue).toList();
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            map.forEach((key, item) -> {
                if (!(key instanceof String stringKey)) {
                    throw new IllegalArgumentException("Rendering map keys must be strings");
                }
                copy.put(stringKey, freezeValue(item));
            });
            return Collections.unmodifiableMap(copy);
        }
        throw new IllegalArgumentException("Unsupported rendering value type: " + value.getClass().getName());
    }
}
