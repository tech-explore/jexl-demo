package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.Test;

/** Consolidated smoke regression for the approved deny-by-default PoC baseline. */
class SecurityRegressionBaselineTest {

    @Test
    void retainsSupportedExpressionEvaluation() {
        var context = new MapContext();
        context.set("reading", 140);
        context.set("threshold", 135);
        assertEquals(Boolean.TRUE, RestrictedJexlEngine.create()
                .createExpression("reading > threshold && reading + 2 == 142")
                .evaluate(context));
    }

    @Test
    void retainsScalarMethodAndReflectionDenial() {
        var engine = RestrictedJexlEngine.create();
        assertNull(engine.createExpression("''.getClass()").evaluate(new MapContext()));
        assertNull(engine.createExpression("'demo'.toUpperCase()").evaluate(new MapContext()));
    }

    @Test
    void retainsCollectionMethodDenial() {
        assertNull(RestrictedJexlEngine.create()
                .createExpression("[1, 2, 3].size()")
                .evaluate(new MapContext()));
    }

    @Test
    void retainsContextBoundaryRejection() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("service", new Object())));
    }

    @Test
    void retainsStaticAccessDenial() {
        var engine = RestrictedJexlEngine.create();
        try {
            Object result = engine.createExpression("@java.lang.System@getProperty('user.home')")
                    .evaluate(new MapContext());
            assertNull(result, "Static access must not return a value");
        } catch (JexlException expectedDenial) {
            // Parse-time or evaluation-time rejection is an acceptable denial.
        }
    }
}
