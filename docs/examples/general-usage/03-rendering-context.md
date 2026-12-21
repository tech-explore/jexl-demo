# Example 03 — RenderingContext
## Purpose
This example demonstrates how `RenderingContext` provides a validated, immutable snapshot of the values supplied to an expression or template-rendering operation.
It covers:
- Supported scalar values.
- Supported nested maps and lists.
- Defensive copying of caller-owned data.
- Immutable context values.
- Rejection of unsupported Java application objects.
- Validation of nested map keys.
`RenderingContext` is an input boundary. It is not a general-purpose object-binding mechanism.
## Prerequisites
- Java 21.
- Apache Maven 3.9 or later.
- Project dependencies resolved by Maven.
- Familiarity with `ExpressionTemplateRenderer`.
Run commands from the project root.
## 1. Create a context with scalar values
The context accepts the following scalar types:
- `null`
- `Boolean`
- `Integer`
- `Long`
- `Double`
- `BigDecimal`
- `String`
### Java example
```javascript
RenderingContext context = new RenderingContext(Map.of(
  "name", "Alex",
  "age", 35,
  "active", true,
  "score", 98.5));
```
### Read the values
```javascript
String name = (String) context.values().get("name");
Integer age = (Integer) context.values().get("age");
Boolean active = (Boolean) context.values().get("active");
Double score = (Double) context.values().get("score");
```
Expected values:
| Variable | Expected value |
| --- | --- |
| `name` | `Alex` |
| `age` | `35` |
| `active` | `true` |
| `score` | `98.5` |
The returned `values()` map is unmodifiable.
## 2. Defensive snapshot of caller-owned data
The constructor copies the supplied map. Subsequent changes to the caller's original map do not change the context.
### Java example
```javascript
Map<String, Object> input = new LinkedHashMap<>();
input.put("name", "Alex");
input.put("status", "ACTIVE");

RenderingContext context = new RenderingContext(input);

// Modify the original input after construction.
input.put("name", "Changed");
input.put("newValue", "unexpected");
```
The context still contains:
```javascript
name      = Alex
status    = ACTIVE
newValue  = absent
```
This prevents later modifications to the original map from changing the values used by the rendering operation.
## 3. Nested maps and lists
Nested maps and lists are accepted when their contents use supported values.
Map keys must be strings.
### Java example
```javascript
Map<String, Object> input = new LinkedHashMap<>();
input.put("roles", new ArrayList<>(
  List.of("READER", "REVIEWER")));

RenderingContext context = new RenderingContext(input);
```
The nested collection is also copied and exposed as an immutable collection.
For example, changing the original list after context construction does not change the context snapshot.
Attempting to modify the returned nested list throws `UnsupportedOperationException`.
### Important expression-access distinction
Accepting a nested map or list does not imply that expressions can freely access its members.
The restricted JEXL configuration and sandbox determine which expression operations are permitted. Do not assume that a nested object can be accessed using arbitrary property or method syntax.
For the general template examples, scalar collection entries are used to demonstrate iteration.
## 4. Unsupported application objects
Arbitrary Java application objects are rejected.
### Java example
```javascript
Map<String, Object> input = new LinkedHashMap<>();
input.put("applicationObject", new Object());

RenderingContext context = new RenderingContext(input);
```
Expected behavior:
```javascript
IllegalArgumentException
```
Do not pass domain entities, service objects, repositories, framework objects or other arbitrary application instances into the rendering context.
Instead, construct a context containing only the supported values required by the template.
## 5. Invalid nested map keys
Nested maps must use string keys.
### Java example
```javascript
Map<Object, Object> nested = new LinkedHashMap<>();
nested.put(123, "value");

RenderingContext context = new RenderingContext(
  Map.of("metadata", nested));
```
Expected behavior:
```javascript
IllegalArgumentException
```
## 6. Configurable input limits
`RenderingContext` supports two construction forms:
```javascript
new RenderingContext(values);
new RenderingContext(values, resourceControlConfig);
```
The one-argument constructor uses `ResourceControlConfig.DEFAULT`.
The configuration-aware constructor applies the supplied resource-control settings.
Validation includes:
| Limit | What it constrains |
| --- | --- |
| Maximum context variables | Number of top-level variables |
| Maximum context string length | String values and variable names |
| Maximum collection entries | Entries in an individual map or list |
| Maximum nesting depth | Nested map/list depth |
These limits constrain the input accepted by the context. They should not be interpreted as a total serialized-byte or aggregate-entry budget.
See [Resource Controls](../../technical/RESOURCE-CONTROLS.md) for the configuration and limit semantics.
## 7. Use the context for rendering
A context is supplied to the renderer rather than exposing application objects to the expression engine.
```javascript
try (ExpressionTemplateRenderer renderer =
       new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

  RenderingContext context = new RenderingContext(Map.of(
    "recipientName", "Alex",
    "requestNumber", "REQ-2026-0042"));

  String result = renderer.render(
    "Hello ${recipientName}, request ${requestNumber} is ready.",
    context);
}
```
Expected output:
```javascript
Hello Alex, request REQ-2026-0042 is ready.
```
The renderer evaluates the template against the supplied context. The context itself remains an immutable input snapshot.
## 8. Run the executable example
The corresponding regression test is:
`src/test/java/org/xplore/bluesky/poc/jexl/examples/RenderingContextExampleTest.java`
Run it with:
```javascript
mvn -Dtest=RenderingContextExampleTest test
```
The test verifies:
- Supported scalar values are accepted.
- Caller-owned input changes do not modify the snapshot.
- Nested collections are copied and immutable.
- The exposed top-level map is unmodifiable.
- Unsupported application objects are rejected.
- Non-string nested map keys are rejected.
Run the complete test suite with:
```javascript
mvn clean test
```
## 9. Scope and limitations
`RenderingContext` provides input validation, defensive copying and immutability for the supported value types.
It does not provide:
- Authentication or authorization.
- Tenant identity verification.
- Domain-object serialization.
- Arbitrary Java object access.
- A replacement for JEXL permissions or sandbox restrictions.
- A total memory or serialized-payload budget.
The host application remains responsible for preparing authorized input values before constructing the context.
## Related documentation
- [Template Rendering](01-expression-evaluation.md)
- [Template Rendering Example](02-template-rendering.md)
- [Tenant Context Isolation](04-tenant-context-isolation.md)
- [Resource Controls](../../technical/RESOURCE-CONTROLS.md)
- [Security Architecture](../../architecture/SECURITY-ARCHITECTURE.md)