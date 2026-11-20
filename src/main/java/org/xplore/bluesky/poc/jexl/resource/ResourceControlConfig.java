package org.xplore.bluesky.poc.jexl.resource;

import java.time.Duration;
import java.util.Objects;

/**
 * Validated resource-control settings for the JEXL evaluation pipeline.
 *
 * <p>This type defines the v0.5.0 resource-control configuration contract. Individual
 * fields are enforced at their respective pipeline boundaries; constructing this object
 * alone does not impose limits unless the configured pipeline components are used.</p>
 */
public record ResourceControlConfig(
        int maxExpressionLength,
        int maxContextVariables,
        int maxContextStringLength,
        int maxContextNestingDepth,
        int maxCollectionEntries,
        int maxExpressionNestingDepth,
        int maxExpressionTokens,
        int maxExpressionOperators,
        int maxRenderedOutputLength,
        Duration executionTimeout,
        int maxConcurrentEvaluations,
        int maxTemplateIterations) {

    /** Provisional starting profile; values remain subject to JEXL-002 validation. */
    public static final ResourceControlConfig DEFAULT = new ResourceControlConfig(
            4_096,
            50,
            4_096,
            8,
            100,
            16,
            256,
            64,
            16_384,
            Duration.ofMillis(250),
            4,
            1_000);

    public ResourceControlConfig {
        requirePositive(maxExpressionLength, "maxExpressionLength");
        requirePositive(maxContextVariables, "maxContextVariables");
        requirePositive(maxContextStringLength, "maxContextStringLength");
        requirePositive(maxContextNestingDepth, "maxContextNestingDepth");
        requirePositive(maxCollectionEntries, "maxCollectionEntries");
        requirePositive(maxExpressionNestingDepth, "maxExpressionNestingDepth");
        requirePositive(maxExpressionTokens, "maxExpressionTokens");
        requirePositive(maxExpressionOperators, "maxExpressionOperators");
        requirePositive(maxRenderedOutputLength, "maxRenderedOutputLength");
        requirePositive(maxConcurrentEvaluations, "maxConcurrentEvaluations");
        requirePositive(maxTemplateIterations, "maxTemplateIterations");
        Objects.requireNonNull(executionTimeout, "executionTimeout");
        if (executionTimeout.isZero() || executionTimeout.isNegative()) {
            throw new IllegalArgumentException("executionTimeout must be positive");
        }
    }


    /** Backward-compatible constructor for callers using the T01 configuration shape. */
    public ResourceControlConfig(int maxExpressionLength, int maxContextVariables,
            int maxContextStringLength, int maxContextNestingDepth, int maxCollectionEntries,
            int maxRenderedOutputLength, Duration executionTimeout) {
        this(maxExpressionLength, maxContextVariables, maxContextStringLength,
                maxContextNestingDepth, maxCollectionEntries, 16, 256, 64,
                maxRenderedOutputLength, executionTimeout, 4, 1_000);
    }

    /** Backward-compatible constructor for callers using the T01-T05 configuration shape. */
    public ResourceControlConfig(int maxExpressionLength, int maxContextVariables,
            int maxContextStringLength, int maxContextNestingDepth, int maxCollectionEntries,
            int maxExpressionNestingDepth, int maxExpressionTokens, int maxExpressionOperators,
            int maxRenderedOutputLength, Duration executionTimeout) {
        this(maxExpressionLength, maxContextVariables, maxContextStringLength,
                maxContextNestingDepth, maxCollectionEntries, maxExpressionNestingDepth,
                maxExpressionTokens, maxExpressionOperators, maxRenderedOutputLength,
                executionTimeout, 4);
    }


    /** Backward-compatible constructor for the pre-T04 canonical configuration shape. */
    public ResourceControlConfig(int maxExpressionLength, int maxContextVariables,
            int maxContextStringLength, int maxContextNestingDepth, int maxCollectionEntries,
            int maxExpressionNestingDepth, int maxExpressionTokens, int maxExpressionOperators,
            int maxRenderedOutputLength, Duration executionTimeout, int maxConcurrentEvaluations) {
        this(maxExpressionLength, maxContextVariables, maxContextStringLength, maxContextNestingDepth,
                maxCollectionEntries, maxExpressionNestingDepth, maxExpressionTokens, maxExpressionOperators,
                maxRenderedOutputLength, executionTimeout, maxConcurrentEvaluations, 1_000);
    }

    private static void requirePositive(int value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
