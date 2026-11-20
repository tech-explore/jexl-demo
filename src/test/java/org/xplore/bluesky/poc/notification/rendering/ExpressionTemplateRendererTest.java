package org.xplore.bluesky.poc.notification.rendering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.Map;
import java.util.List;
import java.time.Duration;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.junit.jupiter.api.Test;

class ExpressionTemplateRendererTest {
    @Test void rendersStaticTextAndMultipleExpressions() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            var context = new RenderingContext(Map.of("recipientName", "Alex", "taskName", "Review care plan"));
            assertEquals("Hello Alex, task: Review care plan",
                    renderer.render("Hello ${recipientName}, task: ${taskName}", context));
        }
    }

    @Test void rendersExpressionComposition() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            var context = new RenderingContext(Map.of("firstName", "Jordan", "lastName", "Lee", "region", "EU"));
            assertEquals("Hello Jordan Lee — region EU",
                    renderer.render("Hello ${firstName + ' ' + lastName} — region ${region}", context));
        }
    }

    @Test void preservesStaticTextWithoutExpressions() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertEquals("Plain text\nwith two lines",
                    renderer.render("Plain text\nwith two lines", new RenderingContext(Map.of())));
        }
    }

    @Test void rendersIfBranchWhenConditionIsTrue() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\nHello ${name}\n$$else\nNot enabled\n$$endif";
            assertEquals("Hello Alex\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", true, "name", "Alex"))));
        }
    }

    @Test void rendersElseBranchWhenConditionIsFalse() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\nEnabled\n$$else\nDisabled\n$$endif";
            assertEquals("Disabled\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", false))));
        }
    }

    @Test void rendersConditionalSectionsWithWindowsLineEndings() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\r\nEnabled\r\n$$else\r\nDisabled\r\n$$endif";
            assertEquals("Enabled\r\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", true))));
        }
    }

    @Test void supportsNestedConditionalSections() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$if (enabled)\n$$if (priority)\nUrgent\n$$else\nNormal\n$$endif\n$$else\nOff\n$$endif";
            assertEquals("Urgent\n", renderer.render(template,
                    new RenderingContext(Map.of("enabled", true, "priority", true))));
        }
    }

    @Test void rejectsUnmatchedConditionalDirectivesBeforeCompilation() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$if (enabled)\nHello", new RenderingContext(Map.of("enabled", true))));
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$else\nHello\n$$endif", new RenderingContext(Map.of())));
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$if (enabled)\nA\n$$else\nB\n$$else\nC\n$$endif",
                            new RenderingContext(Map.of("enabled", true))));
        }
    }

    @Test void rejectsUnknownTemplateDirectives() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$include externalTemplate", new RenderingContext(Map.of())));
        }
    }

    @Test void rejectsInvalidConditionalExpressionBeforeTemplateCompilation() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class,
                    () -> renderer.render("$$if (enabled &&)\nHello\n$$endif",
                            new RenderingContext(Map.of("enabled", true))));
        }
    }

    @Test void missingConditionVariableFailsPredictablyAtRenderTime() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(RuntimeException.class,
                    () -> renderer.render("$$if (missingFlag)\nHello\n$$endif", new RenderingContext(Map.of())));
        }
    }


    @Test void rendersSimpleListIteration() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$for (var item : items)\n- ${item}\n$$endfor";
            assertEquals("- red\n- blue\n- green\n", renderer.render(template,
                    new RenderingContext(Map.of("items", List.of("red", "blue", "green")))));
        }
    }

    @Test void rendersNestedListIteration() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "$$for (var group : groups)\n$$for (var item : group)\n${item}\n$$endfor\n$$endfor";
            var groups = List.of(List.of("a1", "a2"), List.of("b1"));
            assertEquals("a1\na2\nb1\n",
                    renderer.render(template, new RenderingContext(Map.of("groups", groups))));
        }
    }

    @Test void emptyCollectionRendersNoIterationBody() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertEquals("Before\nAfter", renderer.render(
                    "Before\n$$for (var item : items)\n${item}\n$$endfor\nAfter",
                    new RenderingContext(Map.of("items", List.of()))));
        }
    }

    @Test void missingCollectionFailsPredictably() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(RuntimeException.class, () -> renderer.render(
                    "$$for (var item : missingItems)\n${item}\n$$endfor", new RenderingContext(Map.of())));
        }
    }

    @Test void enforcesAggregateIterationLimitAcrossNestedLoops() {
        ResourceControlConfig limited = new ResourceControlConfig(4096, 50, 4096, 8, 100,
                16, 256, 64, 16384, Duration.ofMillis(250), 4, 3);
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create(), limited)) {
            String template = "$$for (var group : groups)\n$$for (var item : group)\n${item}\n$$endfor\n$$endfor";
            var groups = List.of(List.of("a", "b"), List.of("c", "d"));
            assertThrows(TemplateIterationLimitException.class, () ->
                    renderer.render(template, new RenderingContext(Map.of("groups", groups), limited)));
        }
    }

    @Test void rejectsMalformedOrUnmatchedIterationDirectives() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            assertThrows(ExpressionValidationException.class, () -> renderer.render(
                    "$$for (item items)\n${item}\n$$endfor", new RenderingContext(Map.of("items", List.of(1)))));
            assertThrows(ExpressionValidationException.class, () -> renderer.render(
                    "$$for (var item : items)\n${item}", new RenderingContext(Map.of("items", List.of(1)))));
            assertThrows(ExpressionValidationException.class, () -> renderer.render(
                    "$$endfor", new RenderingContext(Map.of())));
        }
    }


    @Test void rendersDeterministicallyForIdenticalTemplateAndContext() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            String template = "Hello ${name}\n$$for (var item : items)\n- ${item}\n$$endfor";
            RenderingContext context = new RenderingContext(Map.of(
                    "name", "Alex", "items", List.of("one", "two", "three")));
            String first = renderer.render(template, context);
            String second = renderer.render(template, context);
            assertEquals(first, second);
            assertEquals("Hello Alex\n- one\n- two\n- three\n", first);
        }
    }

    @Test void renderingDoesNotMutateCallerOwnedNestedCollections() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            List<Object> sourceItems = new java.util.ArrayList<>();
            sourceItems.add("alpha");
            sourceItems.add("beta");
            Map<String, Object> sourceProfile = new java.util.LinkedHashMap<>();
            sourceProfile.put("name", "Alex");
            Map<String, Object> source = new java.util.LinkedHashMap<>();
            source.put("items", sourceItems);
            source.put("profile", sourceProfile);
            source.put("name", "Alex");

            RenderingContext context = new RenderingContext(source);
            sourceItems.add("later");
            sourceProfile.put("name", "Changed");
            source.put("extra", "outside snapshot");

            assertEquals("Alex\nalpha\nbeta\n", renderer.render(
                    "${name}\n$$for (var item : items)\n${item}\n$$endfor", context));
            assertEquals(List.of("alpha", "beta", "later"), sourceItems);
            assertEquals("Changed", sourceProfile.get("name"));
            assertEquals(List.of("alpha", "beta"), context.values().get("items"));
            assertEquals("Alex", ((Map<?, ?>) context.values().get("profile")).get("name"));
        }
    }

    @Test void renderingContextExposesOnlyUnmodifiableSnapshots() {
        List<String> sourceItems = new java.util.ArrayList<>(List.of("first", "second"));
        Map<String, Object> source = new java.util.LinkedHashMap<>();
        source.put("items", sourceItems);
        RenderingContext context = new RenderingContext(source);

        assertThrows(UnsupportedOperationException.class,
                () -> context.values().put("newValue", "not allowed"));
        assertThrows(UnsupportedOperationException.class,
                () -> ((List<Object>) context.values().get("items")).add("not allowed"));
        assertEquals(List.of("first", "second"), context.values().get("items"));
        assertEquals(List.of("first", "second"), sourceItems);
    }

    @Test void previouslyRenderedContentIsIndependentOfLaterTemplateVersion() {
        try (var renderer = new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {
            RenderingContext context = new RenderingContext(Map.of("message", "accepted"));
            String versionOneTemplate = "Version one: ${message}";
            String acceptedDeliverySnapshot = renderer.render(versionOneTemplate, context);

            String versionTwoTemplate = "Version two: ${message}";
            String newlyRenderedContent = renderer.render(versionTwoTemplate, context);

            assertEquals("Version one: accepted", acceptedDeliverySnapshot);
            assertEquals("Version two: accepted", newlyRenderedContent);
            assertEquals("Version one: accepted", acceptedDeliverySnapshot);
        }
    }

    @Test void rejectsUnsupportedContextObjects() {
        assertThrows(IllegalArgumentException.class,
                () -> new RenderingContext(Map.of("object", new Object())));
    }
}
