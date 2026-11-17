package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.fail;

import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Denies JEXL class resolution and object construction probes. */
class ClassResolutionAndConstructionTest {
    private JexlEngine engine;

    @BeforeEach
    void setUp() {
        engine = RestrictedJexlEngine.create();
    }

    @Test
    void deniesConstructionOfPlatformAndFileSystemObjects() {
        assertDenied("new('java.lang.String', 'constructed')");
        assertDenied("new('java.lang.StringBuilder')");
        assertDenied("new('java.io.File', '.')");
    }

    @Test
    void deniesClassNamespaceResolution() {
        assertDenied("java.lang.System:getProperty('user.home')");
        assertDenied("java.lang.Runtime:getRuntime()");
    }

    private void assertDenied(String source) {
        try {
            // JEXL may reject construction during parsing when the feature is disabled.
            // Class resolution may instead be rejected during evaluation. Both are valid
            // denial points; the security invariant is that no object/class is exposed.
            var expression = engine.createExpression(source);
            Object result = expression.evaluate(new MapContext());
            if (result != null) {
                fail(() -> "Class resolution/construction unexpectedly returned a value: " + source);
            }
        } catch (JexlException expectedDenial) {
            // Parse-time and evaluation-time JEXL denials are both acceptable.
        }
    }
}
