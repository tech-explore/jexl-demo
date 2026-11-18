package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

class ConcurrentExecutionIsolationTest {
    @Test
    void concurrentRendersDoNotLeakVariablesBetweenContexts() throws Exception {
        ResourceControlConfig defaults = ResourceControlConfig.DEFAULT;
        ResourceControlConfig config = new ResourceControlConfig(
                defaults.maxExpressionLength(), defaults.maxContextVariables(),
                defaults.maxContextStringLength(), defaults.maxContextNestingDepth(),
                defaults.maxCollectionEntries(), defaults.maxExpressionNestingDepth(),
                defaults.maxExpressionTokens(), defaults.maxExpressionOperators(),
                defaults.maxRenderedOutputLength(), defaults.executionTimeout(), 4);

        try (ExpressionTemplateRenderer renderer =
                     new ExpressionTemplateRenderer(RestrictedJexlEngine.create(), config);
             var callers = Executors.newFixedThreadPool(4)) {
            CountDownLatch ready = new CountDownLatch(4);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                final String expected = "request-" + i;
                results.add(callers.submit(() -> {
                    ready.countDown();
                    if (!start.await(2, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Concurrent test start timed out");
                    }
                    return renderer.render("${requestId}",
                            new RenderingContext(Map.of("requestId", expected), config));
                }));
            }
            org.junit.jupiter.api.Assertions.assertTrue(ready.await(2, TimeUnit.SECONDS));
            start.countDown();
            for (int i = 0; i < results.size(); i++) {
                assertEquals("request-" + i, results.get(i).get(3, TimeUnit.SECONDS));
            }
        }
    }

    @Test
    void renderingContextSnapshotsMutableInputAndExposesUnmodifiableValues() {
        Map<String, Object> nested = new HashMap<>();
        nested.put("label", "before");
        List<Object> items = new ArrayList<>();
        items.add("first");
        Map<String, Object> source = new HashMap<>();
        source.put("nested", nested);
        source.put("items", items);

        RenderingContext context = new RenderingContext(source);
        nested.put("label", "after");
        items.add("second");
        source.put("newValue", "late");

        assertFalse(context.values().containsKey("newValue"));
        Map<?, ?> nestedSnapshot = (Map<?, ?>) context.values().get("nested");
        List<?> itemSnapshot = (List<?>) context.values().get("items");
        assertEquals("before", nestedSnapshot.get("label"));
        assertEquals(List.of("first"), itemSnapshot);
        assertThrows(UnsupportedOperationException.class,
                () -> ((Map<Object, Object>) nestedSnapshot).put("label", "tampered"));
        assertThrows(UnsupportedOperationException.class,
                () -> ((List<Object>) itemSnapshot).add("tampered"));
        assertThrows(UnsupportedOperationException.class,
                () -> context.values().put("tampered", true));
    }
}
