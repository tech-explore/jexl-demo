package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

class ExpressionCompilerTest {
    private ExpressionCompiler compiler(int capacity) {
        return new ExpressionCompiler(RestrictedJexlEngine.create(), ResourceControlConfig.DEFAULT, capacity);
    }

    @Test void validatesSyntaxWithoutEvaluation() {
        var compiler = compiler(4);
        assertDoesNotThrow(() -> compiler.validate("1 + 2"));
        var error = assertThrows(ExpressionValidationException.class, () -> compiler.validate("1 +"));
        assertEquals("JEXL_SYNTAX_INVALID", error.code());
        assertFalse(error.getMessage().contains("1 +"));
    }

    @Test void cachesAndReusesCompiledExpressions() {
        var compiler = compiler(2);
        var first = compiler.compile("1 + 2");
        var second = compiler.compile("1 + 2");
        assertSame(first, second);
        assertEquals(1, compiler.compilationCount());
        assertEquals(1, compiler.cacheHitCount());
        assertEquals(3, first.evaluate(new org.apache.commons.jexl3.MapContext()));
    }

    @Test void evictsLeastRecentlyUsedEntryAndRemainsBounded() {
        var compiler = compiler(2);
        compiler.compile("1"); compiler.compile("2"); compiler.compile("1"); compiler.compile("3");
        assertEquals(2, compiler.cacheSize());
        long before = compiler.compilationCount();
        compiler.compile("2");
        assertEquals(before + 1, compiler.compilationCount());
    }

    @Test void zeroCapacityDisablesCaching() {
        var compiler = compiler(0);
        assertNotSame(compiler.compile("7"), compiler.compile("7"));
        assertEquals(0, compiler.cacheSize());
    }

    @Test void concurrentCompilationIsSafeAndDeduplicated() throws Exception {
        var compiler = compiler(8);
        try (var pool = Executors.newFixedThreadPool(8)) {
            var tasks = java.util.stream.IntStream.range(0, 32)
                    .<java.util.concurrent.Callable<Object>>mapToObj(i -> () -> compiler.compile("40 + 2"))
                    .toList();
            var results = pool.invokeAll(tasks);
            Object expected = results.getFirst().get();
            for (var result : results) assertSame(expected, result.get());
        }
        assertEquals(1, compiler.compilationCount());
        assertEquals(1, compiler.cacheSize());
    }

    @Test void rejectsExpressionsThatExceedExistingComplexityControls() {
        var compiler = compiler(2);
        String overNestedExpression = "(".repeat(ResourceControlConfig.DEFAULT.maxExpressionNestingDepth() + 1)
                + "1"
                + ")".repeat(ResourceControlConfig.DEFAULT.maxExpressionNestingDepth() + 1);
        var error = assertThrows(ExpressionValidationException.class, () -> compiler.compile(overNestedExpression));
        assertEquals("EXPRESSION_COMPLEXITY_LIMIT", error.code());
    }
}
