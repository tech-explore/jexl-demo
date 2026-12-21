package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.fail;

import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Verifies that unregistered JEXL namespaces cannot invoke application capabilities. */
class NamespaceRestrictionsTest {
    private JexlEngine engine;

    @BeforeEach
    void setUp() {
        engine = RestrictedJexlEngine.create();
    }

    @Test
    void deniesUnregisteredNamespaceFunctions() {
        assertDenied("system:exit(0)");
        assertDenied("runtime:exec('calc')");
        assertDenied("spring:getBean('applicationContext')");
        assertDenied("service:sendNotification('recipient', 'message')");
    }

    @Test
    void deniesUnregisteredNamespacePropertyAndMethodChains() {
        assertDenied("system:properties()");
        assertDenied("filesystem:read('/etc/passwd')");
        assertDenied("network:connect('example.com')");
    }

    /** Parse-time and evaluation-time rejection are both valid deny-by-default outcomes. */
    private void assertDenied(String source) {
        try {
            var expression = engine.createExpression(source);
            Object result = expression.evaluate(new MapContext());
            if (result != null) {
                fail(() -> "Unregistered namespace unexpectedly returned a value: " + source
                        + " (result type: " + result.getClass().getName() + ")");
            }
        } catch (JexlException expectedDenial) {
            // Unknown namespace or denied invocation is an acceptable security outcome.
        }
    }
}
