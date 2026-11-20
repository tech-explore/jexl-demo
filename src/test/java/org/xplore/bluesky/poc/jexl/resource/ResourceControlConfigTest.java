package org.xplore.bluesky.poc.jexl.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ResourceControlConfigTest {

    @Test
    void exposesTheProvisionalDefaultProfile() {
        assertEquals(4_096, ResourceControlConfig.DEFAULT.maxExpressionLength());
        assertEquals(50, ResourceControlConfig.DEFAULT.maxContextVariables());
        assertEquals(4_096, ResourceControlConfig.DEFAULT.maxContextStringLength());
        assertEquals(8, ResourceControlConfig.DEFAULT.maxContextNestingDepth());
        assertEquals(100, ResourceControlConfig.DEFAULT.maxCollectionEntries());
        assertEquals(16, ResourceControlConfig.DEFAULT.maxExpressionNestingDepth());
        assertEquals(256, ResourceControlConfig.DEFAULT.maxExpressionTokens());
        assertEquals(64, ResourceControlConfig.DEFAULT.maxExpressionOperators());
        assertEquals(16_384, ResourceControlConfig.DEFAULT.maxRenderedOutputLength());
        assertEquals(Duration.ofMillis(250), ResourceControlConfig.DEFAULT.executionTimeout());
    }

    @Test
    void rejectsNonPositiveLimits() {
        assertThrows(IllegalArgumentException.class, () -> new ResourceControlConfig(
                0, 50, 4_096, 8, 100, 16_384, Duration.ofMillis(250)));
        assertThrows(IllegalArgumentException.class, () -> new ResourceControlConfig(
                4_096, -1, 4_096, 8, 100, 16_384, Duration.ofMillis(250)));
        assertThrows(IllegalArgumentException.class, () -> new ResourceControlConfig(
                4_096, 50, 4_096, 8, 100, 16_384, Duration.ZERO));
    }

    @Test
    void rejectsNonPositiveConcurrentEvaluationLimit() {
        ResourceControlConfig defaults = ResourceControlConfig.DEFAULT;
        assertThrows(IllegalArgumentException.class, () -> new ResourceControlConfig(
                defaults.maxExpressionLength(), defaults.maxContextVariables(),
                defaults.maxContextStringLength(), defaults.maxContextNestingDepth(),
                defaults.maxCollectionEntries(), defaults.maxExpressionNestingDepth(),
                defaults.maxExpressionTokens(), defaults.maxExpressionOperators(),
                defaults.maxRenderedOutputLength(), defaults.executionTimeout(), 0));
    }


    @Test void defaultTemplateIterationLimitIsPositive() {
        assertEquals(1_000, ResourceControlConfig.DEFAULT.maxTemplateIterations());
    }

    @Test void rejectsNonPositiveTemplateIterationLimit() {
        ResourceControlConfig defaults = ResourceControlConfig.DEFAULT;
        assertThrows(IllegalArgumentException.class, () -> new ResourceControlConfig(
                defaults.maxExpressionLength(), defaults.maxContextVariables(),
                defaults.maxContextStringLength(), defaults.maxContextNestingDepth(),
                defaults.maxCollectionEntries(), defaults.maxExpressionNestingDepth(),
                defaults.maxExpressionTokens(), defaults.maxExpressionOperators(),
                defaults.maxRenderedOutputLength(), defaults.executionTimeout(),
                defaults.maxConcurrentEvaluations(), 0));
    }
}
