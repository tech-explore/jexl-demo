package org.xplore.bluesky.poc.notification.rendering;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlExpression;
import org.apache.commons.jexl3.JexlException;
import org.xplore.bluesky.poc.jexl.resource.ExpressionComplexityValidator;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

/** Validates and compiles expressions with a bounded, synchronized LRU cache. */
public final class ExpressionCompiler {
    public static final int DEFAULT_CACHE_CAPACITY = 256;
    private final JexlEngine engine;
    private final ResourceControlConfig config;
    private final ExpressionComplexityValidator complexityValidator;
    private final int cacheCapacity;
    private final Map<String, JexlExpression> cache;
    private long compilationCount;
    private long cacheHitCount;

    public ExpressionCompiler(JexlEngine engine, ResourceControlConfig config) {
        this(engine, config, DEFAULT_CACHE_CAPACITY);
    }

    public ExpressionCompiler(JexlEngine engine, ResourceControlConfig config, int cacheCapacity) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.config = Objects.requireNonNull(config, "config");
        if (cacheCapacity < 0) throw new IllegalArgumentException("Cache capacity must not be negative");
        this.cacheCapacity = cacheCapacity;
        this.complexityValidator = new ExpressionComplexityValidator(config);
        this.cache = new LinkedHashMap<>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<String, JexlExpression> eldest) {
                return size() > ExpressionCompiler.this.cacheCapacity;
            }
        };
    }

    /** Performs lexical and JEXL parser validation without evaluating the expression. */
    public void validate(String source) {
        Objects.requireNonNull(source, "source");
        validateLimits(source);
        try {
            engine.createExpression(source);
        } catch (JexlException exception) {
            throw new ExpressionValidationException("JEXL_SYNTAX_INVALID", "Expression syntax is invalid");
        }
    }

    /** Returns a reusable immutable JEXL expression; cache access and compilation are serialized. */
    public synchronized JexlExpression compile(String source) {
        Objects.requireNonNull(source, "source");
        validateLimits(source);
        JexlExpression cached = cache.get(source);
        if (cached != null) { cacheHitCount++; return cached; }
        try {
            JexlExpression compiled = engine.createExpression(source);
            compilationCount++;
            if (cacheCapacity > 0) cache.put(source, compiled);
            return compiled;
        } catch (JexlException exception) {
            throw new ExpressionValidationException("JEXL_SYNTAX_INVALID", "Expression syntax is invalid");
        }
    }

    private void validateLimits(String source) {
        if (source.length() > config.maxExpressionLength()) {
            throw new ExpressionValidationException("EXPRESSION_LENGTH_LIMIT", "Expression source exceeds configured maximum of " + config.maxExpressionLength() + " characters");
        }
        try { complexityValidator.validate(source); }
        catch (IllegalArgumentException exception) {
            throw new ExpressionValidationException("EXPRESSION_COMPLEXITY_LIMIT", exception.getMessage());
        }
    }

    public synchronized int cacheSize() { return cache.size(); }
    public int cacheCapacity() { return cacheCapacity; }
    public synchronized long compilationCount() { return compilationCount; }
    public synchronized long cacheHitCount() { return cacheHitCount; }
    public synchronized void clearCache() { cache.clear(); }
}
