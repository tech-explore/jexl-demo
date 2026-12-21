# 04 — Context and Tenant Isolation

## Purpose

Illustrate the in-process separation between request-specific rendering values and shared renderer/compiler infrastructure. Tenant identity and authorization remain host-application responsibilities.

## Mermaid diagram

```mermaid
sequenceDiagram
    autonumber
    participant Host as Host application
    participant Renderer as Shared ExpressionTemplateRenderer
    participant Compiler as Shared ExpressionCompiler
    participant Cache as Compiler-local compiled-expression cache
    participant A as Request A values and render state
    participant B as Request B values and render state
    participant EvalA as Evaluation MapContext A
    participant EvalB as Evaluation MapContext B

    par Request A
        Host->>Host: Authenticate, resolve trusted tenant and authorize
        Host->>A: Build immutable RenderingContext A
        Host->>Renderer: Render with context A
        Renderer->>A: Copy values into render-local state A
        Renderer->>Compiler: Compile or retrieve expression
        Compiler->>Cache: Lookup source
        Cache-->>Compiler: Reusable compiled expression
        Compiler-->>Renderer: Compiled expression
        Renderer->>EvalA: Create new MapContext and copy A values
        Renderer->>EvalA: Evaluate expression
        EvalA-->>Renderer: Result A
        Renderer-->>Host: Output A
    and Request B
        Host->>Host: Authenticate, resolve trusted tenant and authorize
        Host->>B: Build immutable RenderingContext B
        Host->>Renderer: Render with context B
        Renderer->>B: Copy values into render-local state B
        Renderer->>Compiler: Compile or retrieve expression
        Compiler->>Cache: Lookup source
        Cache-->>Compiler: Reusable compiled expression
        Compiler-->>Renderer: Compiled expression
        Renderer->>EvalB: Create new MapContext and copy B values
        Renderer->>EvalB: Evaluate expression
        EvalB-->>Renderer: Result B
        Renderer-->>Host: Output B
    end

    Note over Cache,EvalB: Cache stores compiled expressions, not request values or evaluation contexts
```

## Interpretation

- The host application authenticates the caller, resolves tenant identity from trusted server-side state, authorizes access and supplies only permitted values. The renderer does not implement these steps.
- Each call receives its own `RenderingContext` snapshot. The renderer copies that snapshot into render-local mutable state for the operation.
- Each expression evaluation creates a new `MapContext`. Branch and loop processing also uses child map copies for local variables.
- A shared `ExpressionCompiler` may return the same compiled expression for identical source. The compiler cache does not contain tenant identifiers, principal data, rendering contexts or `MapContext` instances.
- The concurrency limit is attached to the shared renderer's executor instance. There is no per-tenant concurrency quota, fair scheduling guarantee or tenant-specific cache partitioning.
- These are in-process state-separation guarantees. They are not authentication, authorization, tenant-aware data access, distributed isolation or process isolation.

## Implementation references

- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RenderingContext.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java` — render-local map, child maps and `evaluate`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompiler.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/BoundedExpressionExecutor.java`

## Related tests

- `TenantContextIsolationTest`
- `ConcurrentExecutionIsolationTest`
- `ConcurrencyLifecycleAcceptanceTest`
- `ExpressionTemplateRendererTest` — input snapshot and no-mutation coverage

## Related documentation

- [Security architecture](../SECURITY-ARCHITECTURE.md)
- [Tenant isolation technical reference](../../technical/TENANT-ISOLATION.md)
