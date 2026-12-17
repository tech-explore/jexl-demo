package org.xplore.bluesky.poc.jexl.examples;

/**
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: 16/12/2026(Wednesday) 13:44
 */

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

class RenderingContextExampleTest {

  @Test
  void acceptsSupportedScalarValues() {
    RenderingContext context = new RenderingContext(Map.of(
      "name", "Alex",
      "age", 35,
      "active", true,
      "score", 98.5));

    assertEquals("Alex", context.values().get("name"));
    assertEquals(35, context.values().get("age"));
    assertEquals(true, context.values().get("active"));
    assertEquals(98.5, context.values().get("score"));
  }

  @Test
  void createsImmutableSnapshotOfCallerValues() {
    Map<String, Object> input = new LinkedHashMap<>();
    input.put("name", "Alex");
    input.put("status", "ACTIVE");

    RenderingContext context = new RenderingContext(input);

    input.put("name", "Changed");
    input.put("newValue", "unexpected");

    assertEquals("Alex", context.values().get("name"));
    assertEquals(false, context.values().containsKey("newValue"));
  }

  @Test
  void createsImmutableNestedCollectionSnapshot() {
    List<String> roles = new ArrayList<>(
      List.of("READER", "REVIEWER"));

    Map<String, Object> input = new LinkedHashMap<>();
    input.put("roles", roles);

    RenderingContext context = new RenderingContext(input);

    roles.add("ADMIN");

    @SuppressWarnings("unchecked")
    List<String> snapshotRoles =
      (List<String>) context.values().get("roles");

    assertEquals(List.of("READER", "REVIEWER"), snapshotRoles);

    assertThrows(
      UnsupportedOperationException.class,
      () -> snapshotRoles.add("ADMIN"));
  }

  @Test
  void exposesContextValuesAsUnmodifiableMap() {
    RenderingContext context = new RenderingContext(Map.of(
      "name", "Alex"));

    assertThrows(
      UnsupportedOperationException.class,
      () -> context.values().put("name", "Changed"));
  }

  @Test
  void rejectsUnsupportedApplicationObjects() {
    Map<String, Object> input = new LinkedHashMap<>();
    input.put("applicationObject", new Object());

    assertThrows(
      IllegalArgumentException.class,
      () -> new RenderingContext(input));
  }

  @Test
  void rejectsNonStringMapKeysInNestedValues() {
    Map<Object, Object> nested = new LinkedHashMap<>();
    nested.put(123, "value");

    assertThrows(
      IllegalArgumentException.class,
      () -> new RenderingContext(Map.of("metadata", nested)));
  }
}
