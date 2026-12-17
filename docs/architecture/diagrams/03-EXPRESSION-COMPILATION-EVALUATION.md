# 03 — Expression Compilation and Evaluation

## Purpose

Show expression validation, the compiler's per-instance bounded LRU cache, compilation on cache miss, and the separate evaluation context created for each expression evaluation.

## Mermaid diagram

```mermaid
sequenceDiagram
    autonumber
    participant Renderer as ExpressionTemplateRenderer
    participant Compiler as ExpressionCompiler
    participant Validator as ExpressionComplexityValidator
    participant Cache as Compiler-local LRU cache
    participant Engine as Restricted JEXL Engine
    participant Eval as New MapContext

    Renderer->>Compiler: validate(expression source)
    Compiler->>Validator: Check source length and lexical complexity
    Validator-->>Compiler: Validation result
    Compiler->>Engine: createExpression(source) for syntax validation
    Engine-->>Compiler: Syntax result
    Note over Renderer,Compiler: Template validation happens before worker execution

    Renderer->>Compiler: compile(expression source) during evaluation
    Compiler->>Validator: Recheck source length and complexity
    Validator-->>Compiler: Validation result
    Compiler->>Cache: Lookup exact expression source
    alt Cache hit
        Cache-->>Compiler: Return cached JexlExpression
    else Cache miss
        Compiler->>Engine: createExpression(source)
        Engine-->>Compiler: Compiled JexlExpression
        opt Cache capacity is greater than zero
            Compiler->>Cache: Insert expression; evict eldest if over capacity
        end
    end
    Compiler-->>Renderer: Return compiled JexlExpression
    Renderer->>Eval: Create a new MapContext
    Renderer->>Eval: Copy current render-local values
    Renderer->>Eval: Evaluate compiled expression
    Eval-->>Renderer: Evaluation result
```

## Interpretation

- Template pre-validation calls `ExpressionCompiler.validate(...)`. It applies source-length and lexical complexity checks and asks the JEXL engine to parse the expression. This validation call does not populate the compiler cache.
- Runtime evaluation calls `ExpressionCompiler.compile(...)`, which repeats the configured source/complexity checks and looks up the exact expression source in the compiler's cache.
- The cache is a synchronized, access-order `LinkedHashMap` with a default capacity of 256. It belongs to one `ExpressionCompiler` instance. A configured capacity of zero disables caching.
- A cache miss calls `JexlEngine.createExpression(...)`. When caching is enabled, the compiled expression is inserted and the eldest entry is evicted when the capacity is exceeded.
- `ExpressionTemplateRenderer.evaluate(...)` creates a new `MapContext` for each expression evaluation and copies the current values into it. Compiled-expression reuse does not share tenant/request evaluation data.

## Implementation references

- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompiler.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java` — `evaluate`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ExpressionComplexityValidator.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RestrictedJexlEngine.java`

## Related tests

- `ExpressionCompilerTest` — syntax validation, cache reuse, LRU eviction, disabled cache, concurrent compilation and complexity rejection
- `ExpressionTemplateRendererCompilerIntegrationTest` — injected compiler use for interpolation, conditionals and loops
- `TenantContextIsolationTest` — separate evaluation contexts and separate compiler caches

## Related documentation

- [Component design](../COMPONENT-DESIGN.md)
- [Tenant isolation](../../technical/TENANT-ISOLATION.md)
