package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;
import java.util.Map;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Verifies collection and map operations remain unavailable under the deny-all sandbox. */
class CollectionAccessRestrictionsTest {
    private JexlEngine engine;
    private MapContext context;

    @BeforeEach
    void setUp() {
        engine = RestrictedJexlEngine.create();
        var renderingContext = new RenderingContext(Map.of(
                "labels", List.of("urgent", "clinical"),
                "attributes", Map.of("classification", "restricted", "region", "eu")));
        context = new MapContext();
        renderingContext.values().forEach(context::set);
    }

    @Test
    void deniesListIndexAccess() {
        assertDenied("labels[0]");
        assertDenied("labels[1]");
    }

    @Test
    void deniesListIntrospectionAndSearchMethods() {
        assertDenied("labels.size()");
        assertDenied("labels.isEmpty()");
        assertDenied("labels.contains('urgent')");
        assertDenied("labels.iterator()");
    }

    @Test
    void deniesMapKeyLookupAndIntrospection() {
        assertDenied("attributes['classification']");
        assertDenied("attributes.get('classification')");
        assertDenied("attributes.size()");
        assertDenied("attributes.keySet()");
        assertDenied("attributes.values()");
    }

    @Test
    void deniesCollectionChainingAndNestedAccess() {
        assertDenied("labels[0].getClass()");
        assertDenied("attributes['classification'].getClass()");
    }

    private void assertDenied(String source) {
        try {
            Object result = engine.createExpression(source).evaluate(context);
            assertTrue(result == null,
                    () -> "Expected collection access to be denied, but expression returned: " + result
                            + " for " + source);
        } catch (JexlException expectedDenial) {
            // Parse-time/evaluation-time rejection is an acceptable denial outcome.
        } catch (RuntimeException unexpected) {
            fail("Unexpected failure while checking denial for: " + source, unexpected);
        }
    }
}
