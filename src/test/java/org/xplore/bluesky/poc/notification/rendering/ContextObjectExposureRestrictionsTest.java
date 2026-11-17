package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.MapContext;
import org.junit.jupiter.api.Test;

/** Verifies that only recursively approved scalar data can cross the rendering-context boundary. */
class ContextObjectExposureRestrictionsTest {

    @Test
    void rejectsApplicationServiceObjects() {
        assertRejected("service", new ApplicationService());
    }

    @Test
    void rejectsSecurityPrincipalAndAuthenticationObjects() {
        assertRejected("principal", new SecurityPrincipal());
        assertRejected("authentication", new AuthenticationContext());
    }

    @Test
    void rejectsRequestAndSessionLikeObjects() {
        assertRejected("request", new RequestContext());
        assertRejected("session", new SessionContext());
    }

    @Test
    void rejectsInfrastructureObjects() {
        assertRejected("classLoader", ContextObjectExposureRestrictionsTest.class.getClassLoader());
        assertRejected("thread", Thread.currentThread());
        assertRejected("runtime", Runtime.getRuntime());
    }

    @Test
    void rejectsSensitiveObjectsWhenNestedInsideMapsOrLists() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("metadata", Map.of("service", new ApplicationService()))));
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("items", List.of("safe", new SecurityPrincipal()))));
    }

    @Test
    void acceptsOnlyExplicitScalarValuesAndDoesNotExposeUnprovidedVariables() {
        RenderingContext renderingContext = new RenderingContext(Map.of(
                "recipientName", "Jordan Lee", "attempts", 2, "enabled", true));
        MapContext jexlContext = new MapContext();
        renderingContext.values().forEach(jexlContext::set);

        assertEquals("Jordan Lee", jexlContext.get("recipientName"));
        assertEquals(2, jexlContext.get("attempts"));
        assertEquals(true, jexlContext.get("enabled"));
        assertThrows(JexlException.class,
                () -> RestrictedJexlEngine.create().createExpression("applicationContext").evaluate(jexlContext));
        assertThrows(JexlException.class,
                () -> RestrictedJexlEngine.create().createExpression("securityContext").evaluate(jexlContext));
    }

    @Test
    void copiesInputValuesSoLaterCallerMutationCannotReplaceAcceptedContextValues() {
        var source = new java.util.LinkedHashMap<String, Object>();
        source.put("recipientName", "Jordan Lee");
        RenderingContext renderingContext = new RenderingContext(source);
        source.put("recipientName", "Changed by caller");

        assertEquals("Jordan Lee", renderingContext.values().get("recipientName"));
    }

    private static void assertRejected(String name, Object value) {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of(name, value)), name);
    }

    static final class ApplicationService {
        public String performPrivilegedAction() { return "must-not-be-exposed"; }
    }

    static final class SecurityPrincipal {
        public String getAuthorities() { return "ADMIN"; }
    }

    static final class AuthenticationContext {
        public String getCredentials() { return "secret"; }
    }

    static final class RequestContext {
        public String getHeader(String name) { return "sensitive"; }
    }

    static final class SessionContext {
        public Object getAttribute(String name) { return new Object(); }
    }
}
