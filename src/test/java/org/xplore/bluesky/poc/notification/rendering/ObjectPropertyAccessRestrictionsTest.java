package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Validates the boundary between approved scalar/map data and Java object properties. */
class ObjectPropertyAccessRestrictionsTest {
    private JexlEngine engine;

    @BeforeEach
    void setUp() {
        engine = RestrictedJexlEngine.create();
    }

    @Test
    void rejectsJavaBeanWithReadableProperties() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("profile", new ExposedBean())));
    }

    @Test
    void rejectsRecordObjectsEvenWhenTheyContainOnlyStrings() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("profile", new ProfileRecord("Jordan"))));
    }

    @Test
    void rejectsPlatformObjectsRatherThanExposingTheirProperties() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("createdAt", Instant.parse("2026-01-01T00:00:00Z"))));
    }

    @Test
    void deniesNestedMapPropertyLookupUnderDenyAllSandbox() {
        var renderingContext = new RenderingContext(Map.of(
                "recipient", Map.of("displayName", "Jordan Lee", "locale", "en")));
        var context = new MapContext();
        renderingContext.values().forEach(context::set);

        assertThrows(JexlException.class,
                () -> engine.createExpression("recipient.displayName").evaluate(context));
        assertThrows(JexlException.class,
                () -> engine.createExpression("recipient.locale").evaluate(context));
    }

    @Test
    void deniesIndexedAccessToScalarListsUnderDenyAllSandbox() {
        var renderingContext = new RenderingContext(Map.of("labels", List.of("urgent", "clinical")));
        var context = new MapContext();
        renderingContext.values().forEach(context::set);

        assertThrows(JexlException.class,
                () -> engine.createExpression("labels[0]").evaluate(context));
        assertThrows(JexlException.class,
                () -> engine.createExpression("labels[1]").evaluate(context));
    }

    @Test
    void rejectsNonStringMapKeysAtTheContextBoundary() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("attributes", Map.of(42, "not-allowed"))));
    }

    public static final class ExposedBean {
        public String getSecret() { return "must-not-be-exposed"; }
        public String reveal() { return "must-not-be-invoked"; }
    }

    private record ProfileRecord(String displayName) { }
}
