
# JEXL Expression Demo — User Manual

**Project version:** `0.8.0`  
**Documentation status:** Incremental user manual for the JEXL Demo implementation baseline.
This manual describes the JEXL-006 implementation baseline and the subsequently recorded JEXL-005 verification history. HTML rendering instructions should be read in the context of the applicable JEXL-005 task and its recorded verification status, rather than being treated as universally provisional.
The JEXL-007 Spring Boot integration material describes approved design decisions. It must not be interpreted as evidence that Spring Boot integration is already implemented or available in the current application.

# 1. Purpose

This manual explains how to build, run, and use the standalone JEXL Expression Demo. The project is an experimental Java 21/Maven proof of concept. It is independent of the Clinical MVP Platform and is not approved for production use.

# 2. Prerequisites

- Java Development Kit 21
- Maven 3.9 or later
- Internet access for the first Maven dependency-resolution run

Verify the tools:

```bash
java -version
mvn -version
```

# 3. Build and test

From the `jexl-demo` project root:

```bash
mvn clean test
```

A successful Maven exit code indicates that the current automated test suite passed in that environment. Review test output and retain it as task evidence.

# 4. Run the console demo

Run the fixed demonstration examples:

```bash
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```

Start the interactive prompt:

```bash
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```

The interactive prompt exposes a fixed set of simple values. Enter `:q` to exit.

# 5. Template rendering API

The rendering API is `ExpressionTemplateRenderer` in package:

`org.xplore.bluesky.poc.notification.rendering`

Create the renderer using the restricted engine and supply a `RenderingContext` containing supported scalar/data values. The context boundary rejects arbitrary application objects and creates a defensive snapshot.

## 5.1 Plain-text rendering

Use `renderPlainText(template, context)` to make the intended output format explicit. The legacy `render(template, context)` method remains backward-compatible and has the same plain-text behavior. Plain-text rendering preserves dynamic values literally, including `<`, `>`, `&`, quotes, markup-looking strings, and newline characters. It does not HTML-encode values.

When returning or displaying this output, the caller must use a plain-text content type such as `text/plain; charset=UTF-8`. Rendering alone cannot prevent a downstream client from interpreting a string as HTML if the caller embeds it in an HTML document or labels it as `text/html`. If HTML is intended, use `renderHtml(...)` instead.

## 5.2 HTML rendering

Use `renderHtml(template, context)` when the intended output is HTML. This method retains static template markup and encodes dynamic interpolations for the detected text-node or quoted-attribute context.

Example template:

```html
<p>Hello ${recipientName}</p>
<a href="${targetUrl}" title="${linkTitle}">Open</a>
```

Example values:

- `recipientName`: `<script>alert(1)</script>`
- `targetUrl`: `https://example.test/account?a=1&b=2`
- `linkTitle`: `Account "details"`

The HTML renderer emits the recipient value as text, encodes attribute characters, and validates URL syntax/scheme before attribute encoding.

## 5.3 Unsupported HTML interpolation

Dynamic interpolation is rejected in:

- Unquoted attributes
- Script and style content
- HTML comments
- Unsupported tag/markup positions

Do not interpolate untrusted values into JavaScript, CSS, event-handler attributes, SVG, or raw HTML. Static template markup must come from a trusted and governed source.

## 5.4 Untrusted values and conditional sections

Treat every dynamic context value as untrusted unless the application has an independent reason to trust it. In HTML mode, dynamic values in supported text-node and quoted-attribute positions are encoded for that position. URL attributes additionally undergo the renderer's URI syntax and scheme checks. The same rules apply when an interpolation appears inside a selected `$$if`/`$$else` branch; conditional selection does not make a value trusted.

For example, a conditional branch may contain ordinary HTML markup and a dynamic value:

```text
$$if (showDetails)
<p title="${detail}">${detail}</p>
$$else
<p>Details unavailable</p>
$$endif
```

The `detail` value is encoded independently in the title attribute and text node. URL attributes in conditional branches remain subject to URL validation. An unsafe URL or an unsupported interpolation context fails rendering; callers should handle that failure without returning partially rendered content. Do not use conditional directives to place dynamic values into JavaScript, CSS, event-handler attributes, unquoted attributes, comments, or raw HTML.


## 5.5 Encoding is not sanitization

`renderHtml(...)` encodes dynamic values for supported HTML contexts; it does not sanitize HTML markup. The renderer does not provide a limited-HTML mode or an HTML allowlist. Static markup in the template is preserved exactly, including potentially dangerous elements or attributes. Consequently, template source must be trusted, reviewed, and protected from untrusted modification.

Dynamic expressions in unsupported contexts (including script, event-handler, and style-attribute contexts) are rejected. Unsafe URL schemes are rejected rather than rewritten. If an application needs to accept user-authored rich HTML, it must use a separately selected and vetted HTML sanitizer with an explicit allowlist before that markup is trusted. This capability is outside the demo's scope.

If rendering fails, treat the entire render as failed and do not publish any partial content. The renderer returns a complete string only after successful rendering.


# 6. Template composition

The renderer supports `${...}` and `#{...}` expressions, conditional sections, and bounded list iteration. The supported conditional syntax is:

```text
$$if (enabled)
Hello ${recipientName}
$$else
Not enabled
$$endif
```

The supported iteration syntax is:

```text
$$for (var item : items)
${item}
$$endfor
```

Nested conditionals and iterations are supported within the renderer's configured limits. Unsupported directives and external template includes are rejected.


# 7. Rendering Context
## 7.1 Overview
The `RenderingContext` class provides an immutable, bounded input boundary for template rendering.
It carries the values that a template is allowed to access during a rendering operation. The context is created by the application and passed to `ExpressionTemplateRenderer`.
The implementation provides the following guarantees:
- Input values are copied when the context is constructed.
- Top-level and nested maps and lists are made unmodifiable.
- Only explicitly supported Java value types are accepted.
- Context variable count, string length, collection size and nesting depth are subject to configurable resource limits.
- Arbitrary application objects are rejected.
`RenderingContext` does not perform authentication, authorization or tenant identification. Those responsibilities remain with the host application.
## 7.2 Creating a RenderingContext
The `RenderingContext` class provides two public constructors.
### Using default resource limits
Use the one-argument constructor when the default `ResourceControlConfig` limits are appropriate.
```javascript
RenderingContext context = new RenderingContext(
    Map.of(
        "tenantId", "tenant-1",
        "principal", "user-1",
        "scope", "notification"
    )
);
```
This constructor uses `ResourceControlConfig.DEFAULT`.
### Using an explicit resource configuration
Use the two-argument constructor when the rendering operation requires a specific resource configuration.
```javascript
ResourceControlConfig config = ResourceControlConfig.DEFAULT;

RenderingContext context = new RenderingContext(
    Map.of(
        "tenantId", "tenant-1",
        "principal", "user-1",
        "scope", "notification"
    ),
    config
);
```
The supplied configuration controls the permitted input size and nesting limits.
## 7.3 Supported Context Values
The context accepts the following value types:
| Category | Supported types |
| --- | --- |
| Null | `null` |
| Boolean | `Boolean` |
| Integer numbers | `Integer`, `Long` |
| Decimal numbers | `Double`, `BigDecimal` |
| Text | `String` |
| Collections | `List<?>` containing supported values |
| Maps | `Map<?, ?>` with string keys and supported values |
Nested maps and lists are supported.
Example:
```javascript
Map<String, Object> patient = Map.of(
    "patientId", "patient-1001",
    "age", 45,
    "active", true
);

Map<String, Object> contextValues = Map.of(
    "tenantId", "tenant-1",
    "patient", patient,
    "measurements", List.of(
        Map.of("type", "bloodPressure", "value", 120),
        Map.of("type", "heartRate", "value", 72)
    )
);

RenderingContext context = new RenderingContext(contextValues);
```
Templates can access the values using the supported JEXL expression syntax and the configured engine restrictions.
Arbitrary application objects, custom domain objects and unsupported collection types are not accepted as rendering values. Unsupported values result in an `IllegalArgumentException`.
## 7.4 Defensive Copying and Immutability
`RenderingContext` creates a defensive copy of the supplied input.
The implementation:
1. Copies the top-level input map into a `LinkedHashMap`.
2. Recursively copies supported nested maps.
3. Recursively copies supported nested lists.
4. Wraps maps and lists in unmodifiable collections.
5. Validates supported value types and configured resource limits during construction.
The `values()` method returns the unmodifiable context map.
Consequently, changes to the original input collections after construction do not change the context snapshot. Callers also cannot modify the context through the map returned by `values()`.
This prevents a caller from changing rendering input after the context has been created.
## 7.5 Resource Limits
The context uses `ResourceControlConfig` to enforce input boundaries.
The following limits are relevant to context construction:
| Configuration property | Purpose |
| --- | --- |
| `maxContextVariables` | Maximum number of top-level context variables |
| `maxContextStringLength` | Maximum permitted length of context variable names, map keys and string values |
| `maxCollectionEntries` | Maximum number of entries in an individual map or list |
| `maxContextNestingDepth` | Maximum permitted nesting depth for maps and lists |
If an input exceeds a configured limit, construction fails with an `IllegalArgumentException`.
These limits help prevent unexpectedly large or deeply nested rendering inputs from consuming excessive resources.
## 7.6 Rendering with a Context
Create a `RenderingContext` for the rendering operation and pass it to the renderer.
```javascript
RenderingContext context = new RenderingContext(
    Map.of(
        "tenantId", "tenant-1",
        "principal", "user-1",
        "scope", "notification"
    )
);

String template =
    "${tenantId}|${principal}|${scope}";

String result = renderer.render(template, context);
```
The context represents the input snapshot for that rendering operation.
For independent requests, create independent contexts. Do not keep request-specific values in shared mutable application state.
## 7.7 Context Lifecycle
The recommended lifecycle is:
1. The host application authenticates the incoming request.
2. The host application determines the tenant and principal using trusted server-side information.
3. The host application performs the required authorization checks.
4. The application prepares the permitted rendering values.
5. The application creates a `RenderingContext`.
6. The context is passed to `ExpressionTemplateRenderer`.
7. The rendering operation completes using that context.
The following diagram illustrates the lifecycle.
```mermaid
flowchart TD
    A["Incoming request"] --> B["Host application authentication"]
    B --> C["Resolve trusted tenant and principal"]
    C --> D["Perform authorization"]
    D --> E["Prepare permitted rendering values"]
    E --> F["Create RenderingContext"]
    F --> G["ExpressionTemplateRenderer"]
    G --> H["Rendered output"]
```
The JEXL rendering component receives the prepared context. It does not independently establish the caller's identity or authorization.

## 7.8 Nested Map and Collection Inputs
`RenderingContext` accepts supported primitive values, lists and maps with String keys. Nested structures are recursively validated and defensively copied according to the configured resource limits.
Acceptance of a nested map as input data does not imply that arbitrary nested map property access or general Map/List introspection is enabled in JEXL expressions.
The restricted JEXL engine retains its deny-all sandbox policy. Broad Map/List introspection is not enabled as a convenience for accessing nested input structures.
Applications must therefore distinguish between:
- **Input validation and storage:** supported nested map and collection structures can be supplied to `RenderingContext`, subject to configured limits.
- **Expression access:** access remains governed by the restricted engine and sandbox policy. Do not assume that nested property navigation, arbitrary method calls or collection introspection are supported.
Do not pass application objects, service objects, persistence entities or other unrestricted objects into the rendering context. Unsupported input types are rejected by the context validation boundary.
# 8. Tenant Context Isolation
## 8.1 Overview
The JEXL rendering implementation supports independent rendering contexts for separate requests, including requests associated with different tenants.
The isolation model is based on:
- Independent input contexts for rendering operations.
- Independent JEXL evaluation contexts.
- Reuse of compiled expressions without sharing request-specific evaluation values.
- A shared renderer supporting concurrent rendering operations.
The implementation demonstrates in-process rendering-context isolation. It does not implement a complete multi-tenant authentication or authorization system.
## 8.2 Compiled Expression and Evaluation Context Isolation
A compiled expression represents the compiled expression structure. Request-specific values are supplied separately through a JEXL evaluation context.
The `TenantContextIsolationTest` verifies that the same compiled expression can be evaluated with two independent `MapContext` instances.
Example based on the test:
```javascript
ExpressionCompiler compiler = new ExpressionCompiler(
    RestrictedJexlEngine.create(),
    ResourceControlConfig.DEFAULT,
    8
);

var compiled = compiler.compile(
    "tenantLabel + ':' + userLabel"
);

MapContext tenantA = new MapContext();
tenantA.set("tenantLabel", "tenant-A");
tenantA.set("userLabel", "Alice");

MapContext tenantB = new MapContext();
tenantB.set("tenantLabel", "tenant-B");
tenantB.set("userLabel", "Bob");

assertEquals("tenant-A:Alice", compiled.evaluate(tenantA));
assertEquals("tenant-B:Bob", compiled.evaluate(tenantB));
```
The test also verifies that compiling the same expression again through the same compiler returns the cached compiled expression and does not increase the compilation count.
The important distinction is that the compiled expression is reused, while the evaluation data remains in the separately supplied `MapContext` instances.
## 8.3 Concurrent Rendering with Independent Contexts
A shared `ExpressionTemplateRenderer` can process concurrent rendering operations using independent `RenderingContext` instances.
The regression test creates eight concurrent rendering tasks. Each task:
1. Creates its own context.
2. Supplies its own tenant identifier, principal and scope.
3. Uses the shared renderer.
4. Verifies that the returned output contains its own values.
Example of the context construction used by the test:
```javascript
RenderingContext context = new RenderingContext(
    Map.of(
        "tenantId", "tenant-" + tenant,
        "principal", "user-" + tenant,
        "scope", "scope-" + tenant
    ),
    config
);

return renderer.render(
    "${tenantId}|${principal}|${scope}",
    context
);
```
The expected output for each task is:
```javascript
tenant-0|user-0|scope-0
tenant-1|user-1|scope-1
tenant-2|user-2|scope-2
...
tenant-7|user-7|scope-7
```
Each operation must retain its own input values, even when multiple operations execute concurrently.
The following diagram illustrates this arrangement.
```mermaid
flowchart TD
    R["Shared ExpressionTemplateRenderer"]

    R --> A["Rendering operation A"]
    R --> B["Rendering operation B"]
    R --> C["Rendering operation C"]

    A --> CA["RenderingContext A"]
    B --> CB["RenderingContext B"]
    C --> CC["RenderingContext C"]

    CA --> EA["Evaluation A"]
    CB --> EB["Evaluation B"]
    CC --> EC["Evaluation C"]

    EA --> OA["Output A"]
    EB --> OB["Output B"]
    EC --> OC["Output C"]

    CACHE["Compiled expression cache"]
    CACHE -.-> EA
    CACHE -.-> EB
    CACHE -.-> EC
```
The diagram represents the isolation model: rendering inputs and evaluation state are independent, while compiled expression structures may be reused.
## 8.4 Compiler Cache Isolation
Each `ExpressionCompiler` instance maintains its own compiled-expression cache.
The regression test creates two compiler instances, compiles the same expression through both and verifies that:
- The compiled expression instances are different.
- Each compiler has its own cache entry.
- Each compiler reports a cache size of one.
This confirms that separate compiler instances do not share cache entries.
## 8.5 Host Application Responsibilities
The rendering component provides input isolation, but the host application remains responsible for enforcing tenant security.
The host application must:
- Authenticate the request.
- Resolve the tenant from trusted server-side context.
- Verify that the authenticated principal is permitted to access the tenant and requested data.
- Load only data that the principal is authorized to access.
- Construct a separate `RenderingContext` for each rendering operation.
- Avoid placing tenant-specific request data in shared mutable state.
- Ensure that background tasks and asynchronous processing preserve the correct tenant context.
- Apply equivalent isolation to application-level caches, repositories and service-layer data access.
Do not trust a tenant identifier supplied directly by an untrusted client without validating it against the authenticated principal's permissions.
## 8.6 Security Boundaries and Limitations
The current implementation demonstrates in-process isolation of rendering inputs and evaluation state.
It does not provide:
- User authentication.
- Tenant discovery or tenant identity verification.
- Role-based or attribute-based authorization.
- Tenant-aware database access.
- Automatic tenant context propagation across services.
- Distributed tenant isolation across multiple application instances.
These responsibilities must be implemented by the host application and its surrounding platform architecture.
The restricted JEXL engine and its sandbox remain responsible for limiting expression capabilities. Context isolation does not replace expression sandboxing or authorization.
If future implementations introduce tenant-specific engine configuration, such as different namespaces, permissions, functions or sandbox policies, the compiler/cache design must ensure that compiled expressions cannot be reused across incompatible engine configurations.
## 8.7 Verification and Regression Coverage
Tenant-context isolation is covered by `TenantContextIsolationTest`.
| Test method | Verification |
| --- | --- |
| `sharedCompiledExpressionDoesNotShareEvaluationContextBetweenTenants` | Reuses one compiled expression with two independent `MapContext` instances and verifies independent evaluation results. |
| `sharedRendererKeepsConcurrentTenantContextsIndependent` | Runs eight concurrent rendering operations through one shared renderer, each with its own `RenderingContext`. |
| `separateCompilersDoNotShareCacheEntries` | Verifies that separate compiler instances maintain separate cache entries. |
Run the project test suite to execute these regression tests:
```javascript
mvn clean test
```
A successful test run confirms that the covered context-isolation and concurrent-rendering regression scenarios pass.
## 8.8 Summary
The rendering implementation separates compiled expression reuse from request-specific evaluation data.
`RenderingContext` provides an immutable, bounded snapshot of permitted rendering inputs. Independent rendering operations use independent contexts, and the regression tests verify that concurrent requests do not exchange their tenant-like values.
This is an important foundation for safe multi-tenant integration, but authentication, authorization, tenant-aware data access and cross-service context propagation remain responsibilities of the host application.

# 9. Spring Boot Integration — Planned Capability
Spring Boot integration is tracked under JEXL-007 — Spring Boot Integration and Performance Validation.
The following design documents have been approved:
- JEXL-007.1 — Spring Boot Integration Architecture.
- JEXL-007.2 — Dependency Injection and Configuration Design v0.1.
- JEXL-007.3 — Concurrent Execution Test Design v1.0.
- JEXL-007.4 — Performance Benchmarking Strategy v0.2.
The approved design keeps the JEXL core independent of Spring and introduces Spring-managed infrastructure components around it.
The intended component model includes:
- A restricted JEXL engine.
- A shared `ExpressionCompiler` with a bounded, tenant-neutral compilation cache.
- A shared `ExpressionTemplateRenderer`.
- Immutable, centrally configured `ResourceControlConfig`.
- Request-specific `RenderingContext` instances.
- A renderer-owned `BoundedExpressionExecutor`.
**Implementation status:** These approvals describe the target architecture and implementation requirements. They do not establish that the Spring beans, configuration binding, lifecycle integration, or Spring application integration tests have been implemented.
Until JEXL-007 implementation and acceptance are completed, users must not assume that the documented Spring-managed component model is available as a delivered application capability.


# 10. Security guidance

- Use the restricted JEXL engine configuration; do not replace it with a permissive engine.
- Do not expose arbitrary application objects through `RenderingContext`.
- Do not treat `render(...)` as HTML-safe. Use `renderHtml(...)` for HTML output.
- Do not treat output encoding as sanitization or as validation of trusted static template source.
- URL scheme validation is not a host allowlist or a complete destination-trust policy.
- The demo's in-process resource controls are not a hard operating-system CPU or memory boundary.
- Do not use this experimental project as a production security boundary.

# 11. Troubleshooting

| Symptom | Check |
| --- | --- |
| Maven dependency resolution fails | Check network access and Maven repository configuration |
| Tests fail | Review the first failing test and its assertion; rerun `mvn clean test` after changes |
| Expression rejected | Check expression syntax, complexity limits, and the restricted JEXL feature profile |
| Rendering rejected | Check missing values, malformed directives, iteration/output limits, and unsupported HTML interpolation contexts |
| URL rejected | Check URI syntax, whitespace/control characters, and the permitted URL schemes |

# 12. Related documentation

- `README.md` — project overview and quick start
- `docs/TEST-PLAN.md` — consolidated test plan and task evidence
- `docs/OUTPUT-SAFETY-REPORT.md` — JEXL-005 output-safety implementation report
- `docs/SECURITY-THREAT-MODEL.md` — security assumptions and limitations
- `docs/RESOURCE-CONTROL-DESIGN.md` — execution and input/output limits
- `RELEASE-NOTES.md` — release history and exact file-change inventories

