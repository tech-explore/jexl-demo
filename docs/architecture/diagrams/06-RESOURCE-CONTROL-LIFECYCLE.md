# 06 — Resource Control and Executor Lifecycle

## Purpose

Show where input/render limits are enforced, how bounded admission and caller deadlines work, and what timeout/cancellation does—and does not—guarantee.

## Mermaid diagram

```mermaid
flowchart TD
    REQUEST[Caller constructs RenderingContext and submits render request]
    CONTEXT[Context construction applies structural limits]
    PREFLIGHT[Renderer preflight: template validation and parsing]
    SUBMIT[Submit render Callable with configured timeout]
    PERMIT{Semaphore permit acquired?}
    REJECT[Reject immediately: capacity unavailable]
    EXECUTOR[Fixed-size ThreadPoolExecutor<br/>bounded hand-off queue]
    WORKER[Worker executes render operation]
    CONTROLS[Enforce expression complexity, loop iteration and output limits]
    WAIT["Caller waits with Future.get(timeout)"]
    COMPLETE{Operation completes before deadline?}
    RESULT[Return result or propagate operation failure]
    CANCEL["future.cancel(true): request interruption"]
    QUEUED{Task still queued and removed?}
    RELEASE[Release permit for removed queued task]
    RUNNING[Running task may observe interruption and exit]
    NONCOOP[Non-cooperative task continues and retains permit]
    EXIT[Task finally exits; permit is released]
    SATURATED[All permits occupied: subsequent submissions rejected]

    REQUEST --> CONTEXT --> PREFLIGHT --> SUBMIT --> PERMIT
    PERMIT -->|No| REJECT
    PERMIT -->|Yes| EXECUTOR --> WORKER --> CONTROLS
    SUBMIT --> WAIT --> COMPLETE
    CONTROLS --> COMPLETE
    COMPLETE -->|Yes| RESULT
    COMPLETE -->|No| CANCEL --> QUEUED
    QUEUED -->|Yes| RELEASE
    QUEUED -->|No; task already running| RUNNING
    RUNNING -->|Cooperative| EXIT
    RUNNING -->|Ignores interruption| NONCOOP --> SATURATED
    EXIT --> SATURATED
```

## Executor close path

```mermaid
sequenceDiagram
    autonumber
    participant Owner as ExpressionTemplateRenderer
    participant Executor as BoundedExpressionExecutor
    participant Pool as ThreadPoolExecutor

    Owner->>Executor: close()
    Executor->>Pool: shutdownNow()
    Pool-->>Executor: Return queued tasks that did not start
    Executor->>Executor: Cancel returned queued tasks and release their permits
    Note over Executor: Running tasks receive interruption
    Note over Pool: Close does not await graceful termination
```

## Interpretation

- `RenderingContext` applies input-structure limits when the context is constructed. Template validation and parsing happen before submission to the executor.
- `BoundedExpressionExecutor` first acquires a semaphore permit without waiting. If no permit is available, the operation is rejected immediately.
- The executor uses a fixed-size `ThreadPoolExecutor` with an `ArrayBlockingQueue` whose capacity equals the configured concurrency. The semaphore prevents accepted in-flight submissions from exceeding the configured permit count; the queue is a short hand-off buffer, not additional admission capacity.
- The caller waits with `Future.get(timeout)`. This deadline applies to the submitted render operation and caller wait, not to the earlier template validation/parsing phase.
- On timeout or caller interruption, the executor calls `cancel(true)`. If the task is still queued and can be removed, its permit is released. If it is already running, the task retains its permit until its execution wrapper exits and releases it.
- A task that ignores interruption can continue occupying a worker and admission permit. If all permits remain occupied, later requests are rejected. Interruption is a cancellation request, not forced termination.
- The renderer's `close()` delegates to executor `close()`. The executor calls `shutdownNow()`, cancels returned queued tasks and releases their permits. It does not implement a graceful wait followed by forced shutdown.
- Additional controls include expression length/complexity, context structure, template iteration count and rendered output length. These are bounded in-process controls, not hard CPU/heap quotas.

## Implementation references

- `src/main/java/org/xplore/bluesky/poc/jexl/resource/BoundedExpressionExecutor.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfig.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ExpressionComplexityValidator.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RenderingContext.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`

## Related tests

- `BoundedExpressionExecutorTest`
- `BoundedExpressionExecutorConcurrencyTest`
- `ResourceExhaustionRecoveryTest`
- `ResourceInputLimitsTest`
- `ExpressionComplexityValidatorTest`
- `ConcurrencyLifecycleAcceptanceTest`
- `JexlSpringResourcePressureTest`

## Related documentation

- [Execution model](../EXECUTION-MODEL.md)
- [Resource controls](../../technical/RESOURCE-CONTROLS.md)
