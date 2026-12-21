# JEXL Demo Component Design

**Documentation story:** JEXL-DOC-001.5 — Architecture Documentation  
**Project baseline inspected:** `jexl-expression-demo` 0.8.0  
**Status:** Describes implemented components and ownership

## 1. Purpose

This document defines the responsibilities, dependencies, state ownership and lifecycle of the implemented JEXL Demo components. It is a source-oriented description, not a target-state redesign.

## 2. Package boundaries

| Package | Role |
|---|---|
| `org.xplore.bluesky.poc.jexl.demo` | Standalone console demonstration |
| `org.xplore.bluesky.poc.jexl.resource` | Resource configuration, lexical validation and bounded execution |
| `org.xplore.bluesky.poc.jexl.spring` | Spring Boot configuration-properties binding and bean registration |
| `org.xplore.bluesky.poc.notification.rendering` | Restricted engine construction, expression compilation, context boundary and template rendering |

The rendering package currently uses the `notification.rendering` namespace, but the project remains a standalone JEXL demo. This package name does not mean that a notification delivery module is implemented.

## 3. Component catalogue

### 3.1 `RestrictedJexlEngine`

**Package:** `org.xplore.bluesky.poc.notification.rendering`  
**Construction:** `RestrictedJexlEngine.create()`

Responsibilities:

- Construct the Apache Commons JEXL engine.
- Apply `JexlPermissions.NONE`.
- Apply `new JexlSandbox(false)`.
- Set strict mode to `true`, silent mode to `false` and debug mode to `false`.
- Avoid adding class, property or method allowlists.

The class is a static factory with a private constructor. It does not hold a mutable engine field or expose an allowlist-management API.

The permission object and sandbox are separate restrictions. Strict and silent settings affect evaluation behavior; they are not independent security boundaries.

### 3.2 `ExpressionCompiler`

**Package:** `org.xplore.bluesky.poc.notification.rendering`

Responsibilities:

- Enforce `maxExpressionLength`.
- Run `ExpressionComplexityValidator`.
- Perform JEXL parser validation.
- Compile expressions through `JexlEngine.createExpression()`.
- Maintain the compiled-expression cache and cache counters.

`ExpressionCompiler` is the only production component in the inspected source that calls `JexlEngine.createExpression()`.

The cache is an access-order `LinkedHashMap<String, JexlExpression>` with a default capacity of 256. Its key is the expression source. The compiler serializes `compile`, cache inspection/counter access and cache clearing with synchronized methods. A capacity of zero disables insertion into the cache. `validate` checks source limits and invokes the JEXL parser but does not insert a compiled expression into the cache.

State owned by the compiler:

- The engine reference.
- The immutable resource configuration reference.
- An `ExpressionComplexityValidator`.
- The configured cache capacity.
- The cache and compilation/cache-hit counters.

The compiler does not store a request context, tenant identifier, principal or rendered output.

### 3.3 `RenderingContext`

**Package:** `org.xplore.bluesky.poc.notification.rendering`

Responsibilities:

- Enforce the top-level variable-count limit.
- Reject null or blank variable names.
- Validate key and string lengths.
- Accept only supported scalar values and nested `List`/`Map` structures.
- Recursively copy nested collections and expose unmodifiable values.

Accepted scalar types in the inspected implementation:

- `null`
- `Boolean`
- `Integer`
- `Long`
- `Double`
- `BigDecimal`
- `String`

Accepted containers:

- `List<?>` containing supported values.
- `Map<?, ?>` whose keys are `String` and whose values are supported values.

Other application objects are rejected. The implementation does not accept arbitrary POJOs, services, repositories or Spring-managed beans as context values.

The one-argument constructor uses `ResourceControlConfig.DEFAULT`; the two-argument constructor accepts an explicit configuration. The resulting top-level map is unmodifiable. Nested maps are copied and wrapped as unmodifiable maps; lists are copied using `Stream.toList()`.

The context object contains data, not authenticated identity or authorization logic.

### 3.4 `ExpressionTemplateRenderer`

**Package:** `org.xplore.bluesky.poc.notification.rendering`

Responsibilities:

- Validate template expressions and directives.
- Parse the template into an internal node representation.
- Coordinate expression compilation and evaluation.
- Apply conditional and iteration directives.
- Produce plain-text or HTML output.
- Enforce the whole-render execution deadline and output-length limit.
- Own and close its bounded executor.

Public rendering methods:

| Method | Behavior |
|---|---|
| `render(templateSource, renderingContext)` | Legacy rendering contract; dynamic values are not HTML-escaped |
| `renderPlainText(templateSource, renderingContext)` | Explicit plain-text rendering; no HTML interpretation or escaping |
| `renderHtml(templateSource, renderingContext)` | Encodes dynamic interpolations for supported HTML contexts |

The renderer has constructors for compatibility with callers supplying a `JexlEngine`, and a constructor accepting a shared `ExpressionCompiler` and `ResourceControlConfig`. Spring-managed construction uses the shared compiler.

Per-render state includes:

- A parsed node list.
- A local mutable copy of the supplied rendering values.
- A bounded output writer.
- A `RenderState` tracking output mode, literal output used for HTML context detection and cumulative loop iterations.

For each embedded expression evaluation, the renderer asks `ExpressionCompiler` for a compiled expression and creates a new JEXL `MapContext`, then copies the current evaluation values into that context.

The renderer is `AutoCloseable`. Its `close()` method closes the executor it created.

### 3.5 Template parser and node model

The parser is an implementation detail inside `ExpressionTemplateRenderer`.

The node model consists of:

- `TextNode`
- `IfNode`
- `ForNode`

The parser recognizes text, `${...}` and `#{...}` interpolation, and line-oriented directives:

- `$$if (expression)`
- `$$else`
- `$$endif`
- `$$for (variable: expression)` or `$$for (var variable: expression)`
- `$$endfor`

The parser validates directive nesting and termination. It does not expose a public pluggable parser API.

### 3.6 `HtmlOutputEncoder`

**Package:** `org.xplore.bluesky.poc.notification.rendering`

This package-private component detects a limited HTML interpolation context and encodes a dynamic value for:

- HTML text nodes.
- Quoted ordinary attribute values.
- Quoted URL attribute values.

URL attributes recognized by the implementation are `href`, `src`, `action`, `formaction` and `xlink:href`. URL schemes accepted when present are `http`, `https` and `mailto`; relative URLs without a scheme are accepted. Protocol-relative URLs are rejected.

Dynamic interpolation is rejected in script/style content, HTML comments, event-handler attributes, style attributes and unsupported/unquoted attribute positions. The detector is a constrained lexical recognizer, not a complete HTML parser. Static template markup is preserved and is trusted template input; this component is not an HTML sanitizer.

### 3.7 Resource-control components

| Component | Responsibility |
|---|---|
| `ResourceControlConfig` | Immutable record containing validated limits and provisional defaults |
| `ExpressionComplexityValidator` | Lexically counts nesting, tokens and operators before JEXL parser validation |
| `BoundedExpressionExecutor` | Uses a fixed-size `ThreadPoolExecutor`, bounded queue, semaphore admission and caller deadline |
| `ExpressionExecutionTimeoutException` | Controlled timeout/caller-interruption outcome |
| `ExpressionExecutionRejectedException` | Controlled rejection when admission or executor capacity is unavailable |
| `RenderedOutputLimitException` | Rejects output exceeding configured rendered length |
| `TemplateIterationLimitException` | Rejects cumulative loop iteration count above configured maximum |
| `ExpressionValidationException` | Carries a validation error code and safe validation message |

`ResourceControlConfig` validates positive numeric values and a non-null positive timeout. Its default profile is provisional and is not a production capacity recommendation.

### 3.8 Spring integration components

#### `JexlResourceProperties`

Binds the `jexl.resource` property prefix. The class exposes JavaBean properties with defaults matching `ResourceControlConfig.DEFAULT`. `toResourceControlConfig()` constructs the immutable core record; the record constructor remains the final validation authority.

#### `JexlSpringConfiguration`

Registers the following beans:

| Bean factory method | Result |
|---|---|
| `resourceControlConfig(...)` | `ResourceControlConfig` |
| `jexlEngine()` | `JexlEngine` created by `RestrictedJexlEngine.create()` |
| `expressionCompiler(...)` | Shared `ExpressionCompiler` |
| `expressionTemplateRenderer(...)` | Shared `ExpressionTemplateRenderer` |

The renderer bean declares `destroyMethod = "close"`. The renderer owns its executor; the executor is not registered as a separate bean.

Spring's default singleton scope applies to these bean definitions. The request-specific `RenderingContext` is not registered as a singleton.

The repository does not contain a Spring Boot application class. A host Spring application must import or component-scan this configuration.

### 3.9 `JexlExpressionDemo`

The console demonstration provides a standalone entry point for example evaluation and interactive input. It is not the Spring integration entry point and is not a notification delivery application.

## 4. Dependency and state ownership

| Component | Depends on | Mutable state | Shared/request scope |
|---|---|---|---|
| `RestrictedJexlEngine` | Apache Commons JEXL | None in factory class | Factory; engine instance supplied to consumers |
| `ExpressionCompiler` | JEXL engine, resource config, complexity validator | LRU cache and counters | Shared compiler instance |
| `RenderingContext` | Resource config | None after construction; exposes immutable values | Request/input object |
| `ExpressionTemplateRenderer` | Compiler, resource config, executor | Executor resource; render state is local to invocation | Shared renderer; per-call render state |
| `BoundedExpressionExecutor` | Java concurrency APIs | Worker pool and admission semaphore | Owned by renderer |
| `JexlResourceProperties` | Spring Boot configuration binding | Bound property fields | Spring configuration object |
| `JexlSpringConfiguration` | Spring APIs and core factories | None beyond bean construction | Spring configuration |

## 5. Concurrency and thread-safety notes

- `ExpressionCompiler.compile()` is synchronized. Cache access and cache counters are synchronized by the relevant methods.
- `ExpressionTemplateRenderer` keeps parsed nodes, writer, context copy and render state local to each invocation.
- A shared renderer can process concurrent calls through its bounded executor.
- Each expression evaluation receives a newly created `MapContext`.
- `RenderingContext` snapshots supported input data and exposes immutable values.
- `ResourceControlConfig` is a Java record and is immutable.
- The executor limits admitted in-flight render operations to the configured capacity.

Spring singleton scope alone does not make an object thread-safe. The statements above describe the source-level ownership and synchronization mechanisms; they are not a general guarantee for arbitrary objects supplied by a host application.

## 6. Logging

The implementation uses SLF4J logging calls, with Lombok `@Slf4j` where applicable. The project configures Log4j2 as its logging backend.

Operational diagnostics include evaluation identifiers, lengths, durations, active worker counts, queue size, cancellation-request outcome and failure categories. Expression source, context values and rendered content must not be logged. See [Logging Architecture and Conventions](../technical/LOGGING.md).

## 7. Source references

The component responsibilities above are implemented in:

- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RestrictedJexlEngine.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompiler.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RenderingContext.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/HtmlOutputEncoder.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfig.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ExpressionComplexityValidator.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/BoundedExpressionExecutor.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlResourceProperties.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlSpringConfiguration.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/demo/JexlExpressionDemo.java`

## Architecture diagrams

See the [architecture diagram catalogue](diagrams/README.md), especially [01 — Component Architecture](diagrams/01-COMPONENT-ARCHITECTURE.md), [03 — Expression Compilation and Evaluation](diagrams/03-EXPRESSION-COMPILATION-EVALUATION.md) and [07 — Spring Boot Integration](diagrams/07-SPRING-BOOT-INTEGRATION.md).
