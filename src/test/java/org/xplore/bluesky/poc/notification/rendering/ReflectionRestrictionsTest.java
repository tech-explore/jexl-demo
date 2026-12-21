package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.fail;

import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Adversarial reflection probes for the experimental deny-by-default JEXL profile.
 * A denied operation may return null or raise a JEXL evaluation exception.
 */
class ReflectionRestrictionsTest {
    private JexlEngine engine;

    @BeforeEach
    void setUp() {
        engine = RestrictedJexlEngine.create();
    }

    @Test
    void deniesChainedStringClassReflection() {
        assertDenied("''.getClass().getName()");
        assertDenied("''.getClass().getClassLoader()");
        assertDenied("''.getClass().getProtectionDomain()");
    }

    @Test
    void deniesChainedNumericClassReflection() {
        assertDenied("(7).getClass().getName()");
        assertDenied("(7).getClass().getClassLoader()");
    }

    @Test
    void deniesClassMetadataPropertyAccess() {
        assertDenied("''.class");
        assertDenied("(7).class");
    }

    @Test
    void deniesReflectionThroughListElements() {
        assertDenied("['value'][0].getClass()");
        assertDenied("['value'][0].getClass().getName()");
    }

    @Test
    void deniesReflectionThroughMapValues() {
        assertDenied("{'value': 'text'}.value.getClass()");
        assertDenied("{'value': 'text'}.value.getClass().getName()");
    }

    @Test
    void deniesReflectionThroughNestedCollections() {
        assertDenied("{'items': ['text']}.items[0].getClass()");
        assertDenied("{'items': ['text']}.items[0].getClass().getClassLoader()");
    }

    /** Compile before evaluation so parser errors cannot be mistaken for denial. */
    private void assertDenied(String source) {
        var expression = engine.createExpression(source);
        Object result;
        try {
            result = expression.evaluate(new MapContext());
        } catch (JexlException expectedDenial) {
            return;
        }

        if (result != null) {
            fail(() -> "Reflection expression unexpectedly returned a value: " + source
                    + " (result type: " + result.getClass().getName() + ")");
        }
    }
}
