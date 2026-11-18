# JEXL In-Process Execution Model

**Applies to:** JEXL-002-T04 and subsequent resource-control work  
**Baseline:** JEXL Demo 0.4.0  
**Target release:** 0.5.0

## Purpose

This document records the bounded in-process execution model used by the demo. It distinguishes caller deadline handling from actual task termination and resource reclamation.

## Execution flow

```mermaid
flowchart TD
    A[Expression submitted] --> B{Worker slot available?}
    B -->|No| C[Reject execution]
    B -->|Yes| D[Assign to bounded worker]
    D --> E[Execute while caller waits to deadline]
    E --> F{Completed in time?}
    F -->|Yes| G[Return result and release worker]
    F -->|No| H[Return timeout and request cancellation]
    H --> I[Interrupt assigned worker]
    I --> J{Task cooperates?}
    J -->|Yes| K[Task exits and worker slot is released]
    J -->|No| L[Task continues occupying worker slot]
    L --> M{Any worker slots remain?}
    M -->|Yes| N[Other submissions may use remaining slots]
    M -->|No| O[Reject new submissions]
```

## Behavior

1. A submission is accepted only when a worker slot is available within `maxConcurrentEvaluations`.
2. An available worker executes the evaluation while the caller waits up to the configured deadline.
3. If the operation completes in time, its result is returned.
4. If the deadline expires, the caller receives a controlled timeout outcome and cancellation is requested with interruption.
5. A cooperative operation observes interruption and exits, releasing its worker slot.
6. A non-cooperative operation may continue running and retain its worker slot. Other slots remain usable, but submissions are rejected once all configured slots are occupied; work is not accumulated in a queue.

## Guarantees and limitations

- The caller deadline bounds how long the caller waits, subject to JVM scheduling and method-call overhead; it is not a hard real-time guarantee.
- `Future.cancel(true)` requests interruption. It does not prove that the underlying computation has stopped.
- Java does not provide a safe mechanism to forcibly terminate an arbitrary running thread.
- The bounded-worker, zero-capacity-queue policy bounds evaluation worker growth and avoids an accumulating work queue, but stuck tasks can occupy worker slots and deny new evaluation once all slots are occupied.
- Daemon-thread shutdown does not reclaim CPU or heap while a non-cooperative task continues running.
- This in-process model does not establish hard CPU, memory, or execution-time isolation.

If hostile or non-cooperative expressions must be contained with guaranteed termination and resource reclamation, execute them in a separately supervised process with operating-system-enforced CPU/memory limits and a kill/restart policy. Process isolation is not implemented by this demo.


## T06 concurrency update

The executor now supports a configured fixed maximum number of concurrent evaluation workers (`maxConcurrentEvaluations`, provisional default 4). The handoff queue remains zero-capacity. Each accepted task is assigned to an available worker; when all workers are occupied, a new submission is rejected. A timeout still requests interruption only for the corresponding task. A non-cooperative task can continue to occupy its worker; if all workers become occupied by such tasks, all new submissions are rejected. This is bounded concurrency and fail-closed admission, not hard CPU/memory isolation.


## Worker recovery behavior (JEXL-002-T07)

Worker capacity is reusable after a callable completes or throws. When a deadline expires, cancellation
is requested. If the task cooperates with interruption and exits, the worker can serve another request.
If the task ignores interruption, it continues to occupy its worker slot and the zero-capacity handoff
queue causes new submissions to be rejected. When that task eventually exits, the worker slot can be
reused. The recovery tests use latches to control these transitions deterministically.

This behavior limits concurrent in-process tasks; it does not reclaim CPU or memory from a computation
that refuses to stop. Process isolation remains necessary for hard containment.
