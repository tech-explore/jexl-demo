# Tenant Context Isolation — Technical Reference

- **Documentation story:** JEXL-DOC-001.6 — Technical Documentation
- **Project version inspected:** `0.8.0`
- **Status:** Current in-process context-isolation reference

## 1. Purpose and security boundary

This document describes how the JEXL rendering implementation keeps request-specific rendering values separate when compiled expressions and rendering infrastructure are reused. The capability is an in-process context-isolation mechanism. It is not tenant authentication, authorization, data-access isolation or a complete multi-tenant security implementation.

The governing architectural security boundaries are described in [Security Architecture](../architecture/SECURITY-ARCHITECTURE.md). The end-to-end expression and render lifecycle is described in [Execution Model](../architecture/EXECUTION-MODEL.md).

## 2. RenderingContext contract

`RenderingContext` is the input boundary for a render request. Its constructors are:

```java
new RenderingContext(values);
new RenderingContext(values, resourceControlConfig);
```

The one-argument constructor uses `ResourceControlConfig.DEFAULT`. The two-argument constructor applies the supplied configuration. The constructor validates and defensively copies the supplied map. It exposes the resulting top-level map as unmodifiable and recursively freezes nested maps and lists.

Supported values are:

- `null`, `Boolean`, `Integer`, `Long`, `Double` and `BigDecimal`;
- `String` values;
- lists containing supported values; and
- maps with string keys and supported values.

Unsupported application objects and non-string map keys are rejected. The configured limits apply to top-level variable count, string/key length, individual map/list entry count and nested map/list depth. The implementation does not impose a total byte budget or aggregate entry count across the complete context.

The context snapshot protects the renderer from subsequent mutation of the caller's source map and supported nested collections. It does not make arbitrary application objects safe; those objects are rejected rather than passed through.

## 3. Expression and evaluation-state separation

`ExpressionCompiler` compiles expressions and keeps a bounded, synchronized LRU cache keyed by expression source. The default cache capacity is 256. The cache stores compiled `JexlExpression` instances; it does not store tenant values or request-specific rendering contexts.

For each evaluation, `ExpressionTemplateRenderer` obtains the compiled expression and creates a new JEXL `MapContext`, then copies the current evaluation values into that context. The same compiled expression can therefore be evaluated against different `MapContext` instances without sharing the values stored in those contexts.

At the beginning of a render operation, the renderer also copies `RenderingContext.values()` into a render-local map. Conditional branches and loop iterations use child map copies for branch/loop-local variables. The immutable input snapshot is not used as mutable evaluation state.

## 4. Shared renderer and concurrent requests

A shared `ExpressionTemplateRenderer` can process concurrent render requests through its owned `BoundedExpressionExecutor`. Each render receives its own input context, render-local map, output writer and render state. The configured concurrency limit applies to that renderer's executor instance.

The automated concurrency regression test uses a configuration allowing eight concurrent render operations and verifies that each result contains only the values supplied by its own request context. The default executor capacity is four; the eight-request test deliberately overrides that setting to exercise concurrent isolation.

Separate `ExpressionCompiler` instances have separate caches. The test suite verifies that compiling the same source through two compiler instances does not return the same cached expression instance.

## 5. Verified guarantees

The implementation and the referenced regression tests support these claims:

- A `RenderingContext` is an immutable snapshot of the supported input values.
- Supported nested maps and lists are copied and exposed as immutable values.
- One compiled expression can be evaluated against separate request-specific `MapContext` instances.
- Concurrent calls through one shared renderer retain independent request-specific rendering values in the tested scenarios.
- Separate compiler instances maintain separate expression caches.

These are in-process implementation guarantees within the tested boundaries. They do not establish isolation against arbitrary hostile Java code, process-level compromise or external data-access mistakes.

## 6. Responsibilities that remain with the host application

The renderer does not provide:

- authentication or verification of a tenant identifier;
- tenant membership, role or attribute authorization;
- tenant-aware database or service access;
- automatic tenant-context propagation between services or processes;
- distributed isolation across application instances;
- per-tenant concurrency quotas or fair scheduling; or
- tenant-specific cache partitioning or cache authorization.

The host application must derive tenant and principal identity from trusted server-side authentication state, authorize the requested operation, retrieve only permitted data and construct the rendering context from those authorized values. Do not accept a client-supplied tenant identifier as proof of tenant identity.

The restricted JEXL engine and sandbox provide a separate expression-capability boundary. Context isolation does not replace JEXL sandbox restrictions, host authorization or data-access controls.

## 7. Regression coverage

The primary regression class is `TenantContextIsolationTest`:

| Test method | Verified behavior |
|---|---|
| `sharedCompiledExpressionDoesNotShareEvaluationContextBetweenTenants` | One compiled expression evaluates independently against two `MapContext` instances |
| `sharedRendererKeepsConcurrentTenantContextsIndependent` | Eight concurrent render requests retain their own tenant-like, principal and scope values |
| `separateCompilersDoNotShareCacheEntries` | Compiler instances maintain independent cache entries |

Related coverage includes `ResourceInputLimitsTest`, which verifies context size, string/key length, collection-entry and nesting-depth validation, and the renderer concurrency/lifecycle acceptance tests.

Run `mvn clean test` in an environment with Maven and project dependencies available. Maven was not installed in the documentation preparation environment; no fresh test-suite pass is claimed here.

## 8. Related documentation

- [Security Architecture](../architecture/SECURITY-ARCHITECTURE.md)
- [Architecture Component Design](../architecture/COMPONENT-DESIGN.md)
- [Resource Controls](RESOURCE-CONTROLS.md)
- [Tenant-context isolation regression tests](../../src/test/java/org/xplore/bluesky/poc/notification/rendering/TenantContextIsolationTest.java)
