# Example 04 — Tenant Context Isolation
## Purpose
This example demonstrates how separate rendering requests retain independent context values when they reuse the same `ExpressionTemplateRenderer`.
It covers:
- Creating independent tenant-like rendering contexts.
- Sequential rendering using a shared renderer.
- Concurrent rendering using a shared renderer.
- Keeping request-specific values out of shared compiled-expression state.
- Understanding the boundary between rendering-context isolation and host-application security.
**Important:** This is an in-process rendering-context isolation example. It does not implement tenant authentication, authorization, tenant-aware data access or distributed multi-tenant security.
## Prerequisites
- Java 21.
- Apache Maven 3.9 or later.
- Project dependencies resolved by Maven.
- Familiarity with `RenderingContext` and `ExpressionTemplateRenderer`.
Run commands from the project root.
## 1. Create independent rendering contexts
Each rendering request should receive its own `RenderingContext`.
### Java example
```javascript
RenderingContext tenantA = new RenderingContext(Map.of(
  "tenantId", "tenant-A",
  "principal", "Alice"));

RenderingContext tenantB = new RenderingContext(Map.of(
  "tenantId", "tenant-B",
  "principal", "Bob"));
```
These are independent immutable snapshots.
Expected values:
| Context | `tenantId` | `principal` |
| --- | --- | --- |
| Tenant A | `tenant-A` | `Alice` |
| Tenant B | `tenant-B` | `Bob` |
The identifiers and principal names here are illustrative input values. The renderer does not authenticate or validate them.
## 2. Reuse one renderer sequentially
A renderer can be reused for separate requests.
### Java example
```javascript
try (ExpressionTemplateRenderer renderer =
       new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

  String template = "${tenantId}|${principal}";

  RenderingContext tenantA = new RenderingContext(Map.of(
    "tenantId", "tenant-A",
    "principal", "Alice"));

  RenderingContext tenantB = new RenderingContext(Map.of(
    "tenantId", "tenant-B",
    "principal", "Bob"));

  String resultA = renderer.render(template, tenantA);
  String resultB = renderer.render(template, tenantB);
  String resultAAgain = renderer.render(template, tenantA);
}
```
Expected results:
| Operation | Expected output |  |
| --- | --- | --- |
| First Tenant A render | `tenant-A | Alice` |
| Tenant B render | `tenant-B | Bob` |
| Tenant A render again | `tenant-A | Alice` |
The same template and renderer are reused, but the request-specific values remain associated with the supplied context.
## 3. Concurrent rendering
The renderer also supports concurrent render operations within its configured concurrency limits.
The following example illustrates the same principle using independent contexts and concurrent tasks.
### Java example
```javascript
try (ExpressionTemplateRenderer renderer =
       new ExpressionTemplateRenderer(RestrictedJexlEngine.create());
     var executor = Executors.newFixedThreadPool(4)) {

  String template = "${tenantId}|${principal}|${scope}";

  List<Callable<String>> tasks = new ArrayList<>();

  for (int i = 0; i < 4; i++) {
    final int tenantNumber = i;

    tasks.add(() -> {
      RenderingContext context = new RenderingContext(Map.of(
        "tenantId", "tenant-" + tenantNumber,
        "principal", "user-" + tenantNumber,
        "scope", "scope-" + tenantNumber));

      return renderer.render(template, context);
    });
  }

  List<Future<String>> results = executor.invokeAll(tasks);

  for (Future<String> result : results) {
    System.out.println(result.get());
  }
}
```
Expected outputs, in task-submission order:
```javascript
tenant-0|user-0|scope-0
tenant-1|user-1|scope-1
tenant-2|user-2|scope-2
tenant-3|user-3|scope-3
```
Each task creates its own context. The shared renderer does not use one tenant's context as another request's evaluation state.
The renderer's configured concurrency limit still applies. The executor in this example controls task submission; it does not change the renderer's own resource-control settings.
## 4. Why shared compiled expressions do not imply shared tenant values
The implementation separates compiled expressions from request-specific evaluation state.
At a high level:
1. `ExpressionCompiler` compiles expressions and maintains a bounded cache.
2. The cache stores compiled expressions, not tenant-specific context values.
3. Each evaluation creates a new JEXL `MapContext`.
4. The current evaluation values are copied into that evaluation context.
5. A render operation uses its own render-local state and output writer.
This allows compiled expression infrastructure to be reused without placing request-specific values into the shared expression cache.
The separation is an in-process implementation property. It does not protect against incorrect tenant data retrieval or unauthorized context construction in the host application.
## 5. Host-application responsibilities
The host application must establish the actual security boundary before calling the renderer.
It remains responsible for:
- Authenticating the user or service.
- Resolving tenant identity from trusted server-side authentication state.
- Verifying tenant membership.
- Authorizing access to the requested operation and data.
- Retrieving only data the authenticated principal is permitted to access.
- Constructing the rendering context from those authorized values.
- Enforcing tenant-specific policies and quotas where required.
Do not treat a client-supplied `tenantId` as proof of tenant identity.
For example, the following is not a secure tenant-resolution mechanism by itself:
```javascript
RenderingContext context = new RenderingContext(Map.of(
  "tenantId", request.getParameter("tenantId"),
  "principal", request.getParameter("principal")));
```
The values must first be resolved and authorized by the host application.
## 6. What this example does not provide
The rendering subsystem does not provide:
| Capability | Provided by this example? |
| --- | --- |
| Separate request-specific rendering contexts | Yes |
| Immutable context snapshots | Yes |
| Separate evaluation state per render | Yes |
| Tested concurrent context independence | Yes |
| Tenant authentication | No |
| Tenant membership authorization | No |
| Tenant-aware database access | No |
| Automatic tenant propagation across services | No |
| Distributed isolation across application instances | No |
| Per-tenant concurrency quotas or fair scheduling | No |
| Tenant-specific cache authorization | No |
Context isolation is not a substitute for the restricted JEXL engine, host authorization or data-access controls.
## 7. Run the executable example
The corresponding regression test is:
`src/test/java/org/xplore/bluesky/poc/jexl/examples/TenantContextIsolationExampleTest.java`
Run it with:
```javascript
mvn -Dtest=TenantContextIsolationExampleTest test
```
The test verifies:
- Sequential rendering through one shared renderer keeps contexts independent.
- Concurrent rendering through one shared renderer keeps request-specific values independent.
Run the complete test suite with:
```javascript
mvn clean test
```
## Related documentation
- [RenderingContext](03-rendering-context.md)
- [Template Rendering](02-template-rendering.md)
- [Tenant Isolation Technical Reference](../../technical/TENANT-ISOLATION.md)
- [Security Architecture](../../architecture/SECURITY-ARCHITECTURE.md)
- [Execution Model](../../architecture/EXECUTION-MODEL.md)