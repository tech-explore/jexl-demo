# JEXL Rendering and Execution Model

**Documentation story:** JEXL-DOC-001.5 — Architecture Documentation  
**Project baseline inspected:** `jexl-expression-demo` 0.8.0  
**Status:** Describes the current in-process implementation

## 1. Purpose

This document describes the implemented path from template input to rendered output, including validation, compilation, evaluation-context construction, resource limits, bounded execution, timeout behavior and output handling.

The renderer runs in the host JVM. Its timeout and concurrency controls are best-effort in-process controls; they are not hard CPU or memory isolation.

## 2. Render entry points

`ExpressionTemplateRenderer` exposes three methods:

| Method | Output contract |
|---|---|
| `render(...)` | Legacy behavior; does not HTML-escape dynamic values |
| `renderPlainText(...)` | Plain-text output; preserves dynamic values without HTML interpretation or escaping |
| `renderHtml(...)` | HTML output; context-encodes supported dynamic interpolations |

Callers must select the output method that matches the destination. Plain-text output must be transported/published as text with an appropriate media type and charset. The legacy `render(...)` method must not be treated as HTML-safe.

## 3. Template language supported by the renderer

### 3.1 Expression interpolation

The renderer recognizes both `${expression}` and `#{expression}` forms.

The expression boundary scanner accounts for quoted strings and nested delimiters when locating the closing brace. Each embedded expression is validated through `ExpressionCompiler`.

### 3.2 Conditional directives

The renderer supports line-oriented conditional directives:

```text
$$if (enabled)
Enabled content: ${status}
$$else
Disabled content
$$endif
```

The conditional expression must evaluate to a Boolean. A non-Boolean result fails the render.

### 3.3 Iteration directives

The renderer supports a line-oriented loop directive:

```text
$$for (item: items)
Item: ${item}
$$endfor
```

The declaration may also use `var` before the variable name. The collection expression must resolve to an `Iterable`. The loop variable is added to a child copy of the current context for each iteration.

The maximum iteration count is cumulative across loop execution within one render operation.

### 3.4 Parser boundary

The parser is implemented inside `ExpressionTemplateRenderer`. It creates an internal node list consisting of text, conditional and loop nodes. It is not a general-purpose JXLT engine integration or a pluggable parser framework.

## 4. Validation and compilation lifecycle

Before submitting the render operation to the executor, the renderer:

1. Rejects null template source or context.
2. Scans embedded expressions.
3. Validates each embedded expression through `ExpressionCompiler.validate()`.
4. Validates conditional and loop directive structure, including nesting and termination.
5. Parses the template into the internal node representation.

`ExpressionCompiler.validate()` applies the expression length and lexical complexity limits, then calls the JEXL parser through `JexlEngine.createExpression()`. It does not evaluate the expression and does not populate the compiler cache.

When the render operation evaluates an expression, `ExpressionCompiler.compile()` repeats the configured source checks, looks up the expression source in its cache, and either returns the cached compiled expression or compiles and optionally caches a new one.

The compiler cache is a bounded access-order LRU cache. The default capacity is 256. A capacity of zero disables cache insertion. The compiler serializes compilation and cache access using synchronized methods.

`ExpressionCompiler` is the only production class in the inspected source that invokes `JexlEngine.createExpression()`.

## 5. Evaluation-context lifecycle

For each expression evaluation:

1. The renderer obtains a compiled `JexlExpression` from `ExpressionCompiler`.
2. It creates a new Apache Commons JEXL `MapContext`.
3. It copies the current rendering values into that context.
4. It evaluates the compiled expression against that context.

The compiled expression may be reused. The `MapContext` is not reused across expression evaluations.

At the start of each render operation, the renderer copies the immutable `RenderingContext.values()` into a render-local mutable map. Conditional branches and loop iterations use child map copies so branch/loop-local variables do not mutate the caller's context snapshot.

## 6. Input-boundary limits

`RenderingContext` enforces these configured dimensions:

| Setting | Default | Enforcement meaning |
|---|---:|---|
| `maxContextVariables` | 50 | Maximum number of top-level variables |
| `maxContextStringLength` | 4,096 | Maximum Java `String.length()` for accepted strings and string keys |
| `maxContextNestingDepth` | 8 | Maximum nested map/list depth |
| `maxCollectionEntries` | 100 | Maximum entries in each accepted map or list |

Supported values are `null`, `Boolean`, `Integer`, `Long`, `Double`, `BigDecimal`, `String`, lists of supported values and maps with string keys and supported values. Unsupported application objects are rejected.

The constructor recursively copies nested maps and lists and exposes immutable values. These limits validate the data accepted by the rendering boundary; they do not retroactively cap memory already allocated by the caller before constructing the context.

## 7. Expression-complexity limits

`ExpressionCompiler` applies:

| Setting | Default | Meaning |
|---|---:|---|
| `maxExpressionLength` | 4,096 | Maximum source length per embedded expression |
| `maxExpressionNestingDepth` | 16 | Maximum lexical delimiter nesting |
| `maxExpressionTokens` | 256 | Maximum token count under the implementation's lexical counter |
| `maxExpressionOperators` | 64 | Maximum operator count under the implementation's lexical counter |

`ExpressionComplexityValidator` is a conservative lexical guard. It is not a JEXL abstract-syntax-tree cost model, a runtime operation counter or a CPU-cost estimator. JEXL parser validation follows the lexical checks.

The maximum expression length applies to each embedded expression. The inspected renderer does not apply that same limit to the complete static template source.

## 8. Iteration and output limits

| Setting | Default | Enforcement |
|---|---:|---|
| `maxTemplateIterations` | 1,000 | Cumulative loop-item count for a render operation |
| `maxRenderedOutputLength` | 16,384 | Cumulative output length accepted by the bounded writer |

The bounded writer checks the cumulative Java string length before appending. The measure is Java character length (`String.length()` semantics), not encoded byte length or Unicode code-point count.

The output writer bounds accumulated output. It does not guarantee that an expression cannot allocate a large intermediate value before the renderer converts or appends that value.

## 9. Bounded execution and caller deadline

After template preflight validation and parsing, the renderer submits the render execution phase to `BoundedExpressionExecutor`. The configured `executionTimeout` applies to that task, including all embedded evaluations and iteration, rather than resetting for each expression. Time spent in the preceding validation and parsing phase is not included in this executor deadline.

The executor uses:

- A fixed-size `ThreadPoolExecutor` whose core and maximum sizes equal `maxConcurrentEvaluations`.
- A bounded `ArrayBlockingQueue` with capacity equal to `maxConcurrentEvaluations`.
- A `Semaphore` that admits no more than `maxConcurrentEvaluations` in-flight operations.
- Daemon worker threads named with the `jexl-evaluation-` prefix.
- Core-thread timeout after the configured executor keep-alive period.
- An abort rejection policy if the executor cannot accept a task.

The bounded queue is an internal hand-off buffer. Semaphore admission is the controlling in-flight limit; the queue does not authorize additional work beyond that limit.

### 9.1 Successful execution

If the render task completes within the caller's deadline, its result is returned. The admission permit is released when the callable actually exits, with an atomic lease preventing duplicate release.

### 9.2 Capacity rejection

If no admission permit is available, the executor rejects the submission with `ExpressionExecutionRejectedException`. It also maps executor-level rejection to the same controlled exception.

### 9.3 Deadline expiry

If the caller's wait deadline expires:

1. `Future.cancel(true)` is invoked to request cancellation with interruption.
2. If the task is still queued and can be removed, its permit is released.
3. The caller receives `ExpressionExecutionTimeoutException`.
4. A running task retains its permit until the callable actually exits. When the callable exits normally or exceptionally, the permit is released exactly once and the worker capacity becomes available for subsequent work.

A task that ignores interruption can continue running after the caller has received a timeout. It continues to occupy its worker and admission permit. Once all permits are held, new submissions are rejected.

### 9.4 Caller interruption

If the caller thread is interrupted while waiting, the executor requests cancellation, attempts to remove a queued task, restores the caller thread's interrupt flag and returns the controlled timeout/interruption exception.

### 9.5 Shutdown

`ExpressionTemplateRenderer.close()` delegates to `BoundedExpressionExecutor.close()`. The executor invokes `shutdownNow()` and cancels/releases tasks returned from the queue. Interruption of running tasks is still only a request. Shutdown does not forcibly terminate non-cooperative computation.

## 10. HTML output handling

For `renderHtml(...)`, the renderer detects the interpolation context from the literal template prefix immediately preceding the dynamic expression.

Supported contexts:

- HTML text nodes.
- Quoted ordinary attribute values.
- Quoted URL attribute values.

URL attribute names recognized are `href`, `src`, `action`, `formaction` and `xlink:href`. Explicit URL schemes are restricted to `http`, `https` and `mailto`; relative URLs are accepted and protocol-relative URLs are rejected.

Dynamic expressions are rejected in script/style content, HTML comments, event-handler attributes, style attributes and unsupported/unquoted attribute positions.

The context detector is a constrained lexical recognizer, not a complete HTML5 parser. Static template markup is preserved. The renderer does not sanitize static HTML, and the HTML method does not make an untrusted template source safe.

## 11. Failure behavior

| Failure | Outcome |
|---|---|
| Expression source exceeds configured maximum | `ExpressionValidationException` with expression-length code |
| Lexical complexity check fails | `ExpressionValidationException` with expression-complexity code |
| JEXL syntax invalid | `ExpressionValidationException` with syntax code |
| Template directive malformed or unbalanced | `ExpressionValidationException` with directive/template code |
| Conditional expression is not Boolean | Render fails with `IllegalArgumentException` |
| Loop expression is not `Iterable` | Render fails with `IllegalArgumentException` |
| Loop iteration limit exceeded | `TemplateIterationLimitException` |
| Output limit exceeded | `RenderedOutputLimitException` |
| Executor admission unavailable | `ExpressionExecutionRejectedException` |
| Whole-render caller deadline expires or caller is interrupted | `ExpressionExecutionTimeoutException` |
| HTML interpolation context unsupported or URL rejected | Render fails; no raw-value fallback |

A failed render does not produce a successful result. Callers must not treat a timeout as proof that the worker stopped.

## 12. Spring configuration mapping

The Spring adapter binds properties under `jexl.resource`, then calls `JexlResourceProperties.toResourceControlConfig()`. The immutable `ResourceControlConfig` constructor performs positive-value and timeout validation.

The current defaults are:

| Property | Default |
|---|---:|
| `max-expression-length` | 4096 |
| `max-context-variables` | 50 |
| `max-context-string-length` | 4096 |
| `max-context-nesting-depth` | 8 |
| `max-collection-entries` | 100 |
| `max-expression-nesting-depth` | 16 |
| `max-expression-tokens` | 256 |
| `max-expression-operators` | 64 |
| `max-rendered-output-length` | 16384 |
| `execution-timeout` | 250ms |
| `max-concurrent-evaluations` | 4 |
| `max-template-iterations` | 1000 |

The exact YAML configuration is in `src/main/resources/application.yml`.

## 13. Guarantees and limitations

The implementation provides bounded accepted context structures, lexical expression guards, bounded rendered output accumulation, bounded in-flight render admission and a caller wait deadline.

It does not provide:

- A hard real-time deadline.
- Forced termination of arbitrary Java computation.
- Hard per-render CPU or heap limits.
- Process/container isolation.
- Guaranteed reclamation of resources from a non-cooperative task.
- A complete HTML parser or sanitizer.
- A JEXL AST-based complexity or runtime-cost model.

If hostile expressions require guaranteed CPU/memory containment and termination, a separately supervised process with operating-system-enforced limits and a kill/restart policy is required. That architecture is not implemented here.

## 14. Related documents

- [Architecture Overview](ARCHITECTURE-OVERVIEW.md)
- [Component Design](COMPONENT-DESIGN.md)
- [Security Architecture](SECURITY-ARCHITECTURE.md)
- [Resource-control design](../technical/RESOURCE-CONTROLS.md)
- [Execution-safety report](../EXECUTION-SAFETY-REPORT.md)
- [Supported content formats and output-safety policy](../JEXL-005-T01-Supported-Content-Formats-and-Output-Safety-Policy.md)

## Architecture diagrams

See the [architecture diagram catalogue](diagrams/README.md), especially [02 — Rendering Lifecycle](diagrams/02-RENDERING-LIFECYCLE.md), [03 — Expression Compilation and Evaluation](diagrams/03-EXPRESSION-COMPILATION-EVALUATION.md) and [06 — Resource Control and Executor Lifecycle](diagrams/06-RESOURCE-CONTROL-LIFECYCLE.md).
