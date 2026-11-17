package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Functional and adversarial regression tests for the experimental JEXL profile. */
class RestrictedJexlEngineTest {
    private JexlEngine engine;

    @BeforeEach
    void setUp() {
        engine = RestrictedJexlEngine.create();
    }

    @Test
    void evaluatesArithmeticAndComparison() {
        var context = context("reading", 140, "threshold", 135);
        assertEquals(Boolean.TRUE,
                engine.createExpression("reading > threshold && reading + 2 == 142").evaluate(context));
    }

    @Test
    void evaluatesConditionalExpression() {
        var context = context("priority", "HIGH");
        assertEquals("Urgent",
                engine.createExpression("priority == 'HIGH' ? 'Urgent' : 'Normal'").evaluate(context));
    }

    @Test
    void composesMultiPartStringsWithoutCallingJavaMethods() {
        var context = context("firstName", "Jordan", "lastName", "Lee", "region", "EU");
        assertEquals("Jordan Lee (EU)", engine.createExpression(
                "firstName + ' ' + lastName + ' (' + region + ')'").evaluate(context));
    }

    @Test
    void evaluatesRegexAgainstStringValue() {
        var context = context("reference", "ORD-2026-0042");
        assertEquals(Boolean.TRUE, engine.createExpression(
                "reference =~ '^ORD-[0-9]{4}-[0-9]{4}$'").evaluate(context));
    }

    @Test
    void combinesStringComparisonRegexAndConditionalLogic() {
        var context = context("code", "INV-4821", "status", "ACTIVE", "enabled", true);
        assertEquals("Accepted", engine.createExpression(
                "enabled && status == 'ACTIVE' && code =~ '^INV-[0-9]{4}$' ? 'Accepted' : 'Review'")
                .evaluate(context));
    }

    @Test
    void evaluatesBooleanLogic() {
        var context = context("enabled", true, "attempts", 2, "maximumAttempts", 5);
        assertEquals(Boolean.TRUE, engine.createExpression(
                "enabled && attempts < maximumAttempts").evaluate(context));
    }

    @Test
    void deniesStringClassIntrospection() {
        assertNull(engine.createExpression("''.getClass()").evaluate(new MapContext()));
    }

    @Test
    void deniesStringMethodInvocation() {
        assertNull(engine.createExpression("'demo'.toUpperCase()").evaluate(new MapContext()));
    }

    @Test
    void deniesCollectionMethodInvocation() {
        assertNull(engine.createExpression("[1, 2, 3].size()").evaluate(new MapContext()));
    }

    @Test
    void deniesClassIntrospectionOnAnotherScalarType() {
        var context = context("count", 7);
        assertNull(engine.createExpression("count.getClass()").evaluate(context));
    }

    @Test
    void renderingContextRejectsArbitraryApplicationObjects() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("object", new Object())));
    }

    @Test
    void renderingContextAcceptsAndFreezesNestedScalarCollections() {
        var source = new java.util.LinkedHashMap<String, Object>();
        source.put("profile", Map.of("displayName", "Jordan Lee"));
        source.put("tags", new java.util.ArrayList<>(List.of("priority", "external")));

        var renderingContext = new RenderingContext(source);
        source.clear();

        assertEquals("Jordan Lee", ((Map<?, ?>) renderingContext.values().get("profile")).get("displayName"));
        assertEquals(List.of("priority", "external"), renderingContext.values().get("tags"));
        assertThrows(UnsupportedOperationException.class,
                () -> ((List<Object>) renderingContext.values().get("tags")).add("changed"));
    }

    private static MapContext context(Object... pairs) {
        var context = new MapContext();
        for (int index = 0; index < pairs.length; index += 2) {
            context.set((String) pairs[index], pairs[index + 1]);
        }
        return context;
    }
}
