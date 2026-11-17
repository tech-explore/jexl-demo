package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.fail;

import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Adversarial probes for static Java method and field access. */
class StaticAccessRestrictionsTest {
    private JexlEngine engine;

    @BeforeEach
    void setUp() {
        engine = RestrictedJexlEngine.create();
    }

    @Test
    void deniesStaticMethodInvocation() {
        assertDenied("@java.lang.Math@abs(-42)");
        assertDenied("@java.lang.System@getProperty('user.home')");
        assertDenied("@java.lang.System@lineSeparator()");
    }

    @Test
    void deniesStaticFieldAccess() {
        assertDenied("@java.lang.Math@PI");
        assertDenied("@java.lang.Integer@MAX_VALUE");
        assertDenied("@java.lang.Boolean@TRUE");
    }

    /**
     * Static syntax can be rejected while parsing or while evaluating, depending on
     * the JEXL feature/permission gate. Either denial is acceptable; a non-null result
     * would demonstrate successful static access and therefore fail the test.
     */
    private void assertDenied(String source) {
        try {
            var expression = engine.createExpression(source);
            Object result = expression.evaluate(new MapContext());
            if (result != null) {
                fail(() -> "Static access unexpectedly returned a value: " + source
                        + " (result type: " + result.getClass().getName() + ")");
            }
        } catch (JexlException expectedDenial) {
            // Parse-time and evaluation-time JEXL denials are both acceptable.
        }
    }
}
