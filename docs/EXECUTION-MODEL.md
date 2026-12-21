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
6. A non-cooperative operation may continue running and retain its worker slot and admission permit. Other slots remain usable, but submissions are rejected once all configured permits are held. A bounded internal hand-off buffer absorbs worker lifecycle timing; it cannot admit work beyond the configured in-flight limit.

## Guarantees and limitations

- The caller deadline bounds how long the caller waits, subject to JVM scheduling and method-call overhead; it is not a hard real-time guarantee.
- `Future.cancel(true)` requests interruption. It does not prove that the underlying computation has stopped.
- Java does not provide a safe mechanism to forcibly terminate an arbitrary running thread.
- Fixed worker count plus semaphore admission bounds in-flight evaluations. A bounded internal hand-off buffer does not increase admission capacity; stuck tasks retain permits and can deny new evaluations once all permits are held.
- Daemon-thread shutdown does not reclaim CPU or heap while a non-cooperative task continues running.
- This in-process model does not establish hard CPU, memory, or execution-time isolation.

If hostile or non-cooperative expressions must be contained with guaranteed termination and resource reclamation, execute them in a separately supervised process with operating-system-enforced CPU/memory limits and a kill/restart policy. Process isolation is not implemented by this demo.


## T06 concurrency update

The executor supports a configured fixed maximum number of concurrent evaluation workers (`maxConcurrentEvaluations`, provisional default 4). A semaphore admits no more than that number of in-flight operations. The executor has a bounded internal hand-off buffer to avoid false rejection during the short interval between callable completion and worker readiness; the buffer cannot admit additional work beyond the semaphore limit. When all permits are held, a new submission is rejected. A timeout requests interruption only for the corresponding task. A non-cooperative task retains its permit until it actually exits. This is bounded concurrency and fail-closed admission, not hard CPU/memory isolation.


## Worker recovery behavior (JEXL-002-T07)

Worker capacity is reusable after a callable completes or throws. When a deadline expires, cancellation
is requested. If the task cooperates with interruption and exits, the worker can serve another request.
If the task ignores interruption, it continues to occupy its worker slot and the admission semaphore causes new submissions to be rejected once all configured permits are held. When that task eventually exits, the worker slot can be
reused. The recovery tests use latches to control these transitions deterministically.

This behavior limits concurrent in-process tasks; it does not reclaim CPU or memory from a computation
that refuses to stop. Process isolation remains necessary for hard containment.
