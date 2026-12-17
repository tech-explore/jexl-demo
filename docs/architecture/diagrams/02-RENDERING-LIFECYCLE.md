# 02 — Rendering Lifecycle

## Purpose

Describe the order of work for a render request, including the boundary between pre-execution validation/parsing and the bounded worker execution phase.

## Mermaid diagram

```mermaid
flowchart TD
    CALLER[Caller supplies template and RenderingContext]
    CHECK[Check required arguments]
    VALIDATE[Validate template and embedded expressions]
    PARSE[Parse template into renderer node model]
    SUBMIT[Submit render operation to BoundedExpressionExecutor]
    ADMIT{Admission permit available?}
    REJECT[Reject with ExpressionExecutionRejectedException]
    WORKER[Execute render operation on bounded worker]
    STATE[Create render-local value map, output writer and render state]
    NODES[Traverse text, conditional and loop nodes]
    EVAL[Compile or retrieve expression and evaluate with new MapContext]
    HTML{HTML rendering path?}
    ENCODE[Detect supported HTML context and encode dynamic value]
    WRITE[Append value to bounded output writer]
    DONE{Render operation completes before caller deadline?}
    RETURN[Return complete rendered string]
    TIMEOUT[Request cancellation by interruption and report timeout]
    ERROR[Propagate validation, parsing, evaluation or output-limit failure]

    CALLER --> CHECK --> VALIDATE --> PARSE --> SUBMIT --> ADMIT
    ADMIT -->|No| REJECT
    ADMIT -->|Yes| WORKER --> STATE --> NODES --> EVAL --> HTML
    HTML -->|Yes| ENCODE --> WRITE
    HTML -->|No| WRITE
    WRITE --> NODES
    NODES -->|All nodes rendered| DONE
    DONE -->|Yes| RETURN
    DONE -->|No| TIMEOUT
    VALIDATE -->|Invalid| ERROR
    PARSE -->|Invalid| ERROR
    EVAL -->|Evaluation failure| ERROR
    WRITE -->|Output limit exceeded| ERROR
```

## Interpretation

1. `render(...)`, `renderPlainText(...)` and `renderHtml(...)` enter `renderInternal(...)` with different output-mode flags.
2. The renderer validates the template source and embedded expressions, then parses the template before calling `BoundedExpressionExecutor.execute(...)`. These preflight steps are outside the configured execution wait deadline.
3. The submitted operation creates a render-local map, a bounded output writer and render state. It traverses the parsed text, conditional and loop nodes.
4. Each expression is compiled or retrieved through `ExpressionCompiler`, then evaluated using a newly created `MapContext` populated from the current render-local values.
5. HTML context detection and dynamic-value encoding occur only when `renderHtml(...)` selected HTML mode. The other rendering methods do not HTML-escape dynamic values.
6. The executor applies the configured deadline to the caller's wait for the submitted operation. Timeout handling requests cancellation; it does not prove that non-cooperative work has stopped.
7. Output is returned only after the render operation completes successfully. The bounded writer rejects output that exceeds the configured maximum.

## Implementation references

- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java` — `render`, `renderPlainText`, `renderHtml`, `renderInternal`, `renderNodes`, `renderText`, `evaluate`, `validateTemplateSource`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompiler.java` — `validate`, `compile`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/HtmlOutputEncoder.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/BoundedExpressionExecutor.java` — `execute`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfig.java`

## Related tests

- `ExpressionTemplateRendererTest`
- `ExpressionTemplateRendererCompilerIntegrationTest`
- `BoundedExpressionExecutorTest`
- `BoundedExpressionExecutorConcurrencyTest`
- `RenderedOutputLimitTest`
- `TemplateIterationLimit` coverage in `ExpressionTemplateRendererTest`

## Related documentation

- [Execution model](../EXECUTION-MODEL.md)
- [Resource controls](../../technical/RESOURCE-CONTROLS.md)
- [Output safety](../../technical/OUTPUT-SAFETY.md)
