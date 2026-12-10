# JEXL-002 — Resource-Control Configuration Design

**Design increment:** JEXL-002-T01  
**Baseline:** JEXL Demo 0.4.0  
**Target release:** 0.5.0  
**Status:** Configuration contract defined; enforcement is intentionally deferred to subsequent tasks.

## 1. Purpose

Define a single, validated configuration contract for resource controls before adding enforcement to expression compilation, context construction, rendering, or evaluation. This prevents individual tasks from introducing unrelated hard-coded limits.

## 2. Provisional starting profile

The following values are initial engineering defaults for the PoC. They are not yet performance-validated or approved as production limits. JEXL-002-T02 through T07 must validate or revise them using tests and recorded evidence.

| Setting | Default | Intended boundary | Enforcement task |
|---|---:|---|---|
| `maxExpressionLength` | 4,096 characters | Source expression before compilation | T02 |
| `maxContextVariables` | 50 | Number of top-level context variables | T02 |
| `maxContextStringLength` | 4,096 characters | Each context string value and map key | T02 |
| `maxContextNestingDepth` | 8 levels | Recursive map/list input depth | T02 |
| `maxCollectionEntries` | 100 entries | Entries in an accepted map or list | T02 |
| `maxRenderedOutputLength` | 16,384 characters | Final rendered output | T05 |
| `executionTimeout` | 250 ms | Target evaluation deadline | T04 |
| `maxConcurrentEvaluations` | 4 workers | Maximum in-flight evaluation tasks; bounded internal hand-off buffer only | T06 |

Character counts are Java UTF-16 `String.length()` units unless a later task explicitly changes and documents the measurement. Collection limits apply to each collection, not the total number of elements across an entire context, unless later evidence supports a stricter aggregate limit.

## 3. Configuration contract

`ResourceControlConfig` is an immutable Java record. It validates that numeric limits and the timeout are positive. `DEFAULT` supplies the provisional values above.

This task only defines and tests the configuration contract. It does **not** yet enforce any limit against expressions, contexts, output, or execution. Enforcement belongs to the task listed in the table above.

## 4. Timeout semantics and safety caveat

The 250 ms value is a target deadline for evaluation control, not a guarantee that an in-process JEXL evaluation can always be forcibly stopped at that instant. A caller timeout, cancellation request, actual computation termination, and resource reclamation are separate properties. T04 must test and document each property and must not describe a timed-out future as proof that the underlying computation stopped.

If a reliable hard CPU or memory ceiling cannot be demonstrated inside the JVM, the execution-safety report must identify process isolation as the required containment boundary. No process-isolation implementation is included in this task.

## 5. Configuration principles

- One immutable configuration object is passed to the evaluation pipeline; avoid scattered constants.
- Reject invalid configuration at construction time.
- Keep configuration independent of JEXL-specific implementation details where practical.
- Do not weaken `JexlPermissions.NONE` or `JexlSandbox(false)` to implement resource limits.
- Do not claim a limit is enforced until a corresponding boundary check and automated test exist.
- Record any changed default with rationale and test evidence.

## 6. Scope boundary

Included in T01:

- Define the configuration names, units, provisional defaults and enforcement ownership.
- Implement immutable validated configuration representation.
- Test defaults and invalid configuration rejection.
- Document timeout and process-isolation caveats.

Not included in T01:

- Expression/context enforcement (T02) — implemented; owner execution confirmation pending at this delivery.
- Complexity analysis (T03).
- Execution timeout/cancellation implementation (T04).
- Output enforcement (T05).
- Concurrency/state isolation tests (T06).
- Resource exhaustion and recovery tests (T07).
- Final execution-safety report (T08).

## 7. T02 enforcement semantics

- Expression source length is measured using Java `String.length()` and checked on each `${...}` expression before JEXL compilation.
- Context limits are checked before accepted values are copied into the immutable rendering context.
- `maxContextVariables` applies to top-level variables.
- `maxContextStringLength` applies independently to string values, top-level variable names, and nested map keys.
- `maxCollectionEntries` applies to each map or list independently.
- Nesting depth counts each encountered map/list container from the top-level value; scalar top-level values have depth zero.
- Rejection uses `IllegalArgumentException`; no partial context is returned.
- The existing default constructor paths use `ResourceControlConfig.DEFAULT`; overloads permit explicit configuration for tests and callers.

## 8. Exit criteria

T01 is complete when the configuration contract and provisional values are documented, invalid values are rejected by automated tests, and subsequent tasks can implement enforcement without redefining the configuration vocabulary.

## 9. T03 expression complexity and nesting controls

JEXL-002-T03 adds a conservative lexical pre-validation stage before JEXL compilation. The
validator ignores operator and delimiter characters inside quoted string literals and enforces:

| Setting | Provisional default | Meaning |
|---|---:|---|
| `maxExpressionNestingDepth` | 16 | Maximum nested `()`, `[]`, and `{}` delimiter depth |
| `maxExpressionTokens` | 256 | Maximum lexical token count |
| `maxExpressionOperators` | 64 | Maximum operator-token count |

The validator rejects unbalanced delimiters and unterminated quoted strings before handing the
source to JEXL. The limits are applied per `${...}` expression. Existing source-length validation
continues to run first.

**Important limitation:** this is a lexical guard, not a JEXL parser/AST cost model. Token and
operator counts are conservative structural indicators; they do not estimate exact evaluation
cost, prevent every expensive algorithm, or impose CPU/heap ceilings. Comments, language
extensions, and future JEXL syntax must be considered if the expression language is expanded.
The limits remain provisional until measured against representative workloads. T04/T07 and the
execution-safety report must address runtime behavior and process-isolation requirements.


## 10. T04 execution deadline, timeout and cancellation

`ExpressionTemplateRenderer` now evaluates each compiled expression through
`BoundedExpressionExecutor` using the configured `executionTimeout`. The executor has a fixed
worker count, a semaphore that limits admitted in-flight operations to that count, a bounded
internal hand-off buffer, and daemon threads. The hand-off buffer absorbs worker lifecycle
transitions; it cannot admit more operations than the configured capacity. If all admitted
operations are still running, further submissions fail closed with
`ExpressionExecutionRejectedException`.

When the deadline expires, the caller receives
`ExpressionExecutionTimeoutException` and `Future.cancel(true)` requests interruption. If
the caller thread itself is interrupted, the evaluation is cancelled, the caller interrupt
flag is restored, and a controlled timeout exception is returned. Runtime exceptions from the
evaluation are propagated; checked failures are wrapped.

### Guarantees demonstrated by T04

- The caller stops waiting after the configured `Future.get` deadline, subject to normal JVM
  scheduling and method-call overhead. This is not a hard real-time guarantee.
- Timeout triggers a cancellation/interruption request.
- A cooperative operation can observe interruption and exit.
- A non-cooperative operation cannot cause unbounded evaluation-thread or queue growth: its
  admission permit remains held until the operation actually exits, and subsequent submissions
  are rejected when all configured permits are in use.
- Evaluation threads are daemon threads; shutdown requests interruption but cannot force a
  non-cooperative computation to terminate.

### Explicit limitations

Java does not provide a safe mechanism to forcibly terminate an arbitrary running thread.
`Future.cancel(true)` changes the future's state and requests interruption; it does not prove
that the underlying computation stopped. A hostile or non-cooperative expression may retain
one worker indefinitely; if all configured workers are occupied, further evaluations are denied until capacity returns. The daemon-thread
choice prevents that worker alone from keeping JVM shutdown alive, but does not reclaim CPU or
heap while the process remains running.

T04 therefore does not establish a hard CPU, memory, or wall-clock execution ceiling. If the
product requirement is to contain hostile or non-cooperative expressions with guaranteed
termination and resource reclamation, evaluation must move to a separately supervised process
with operating-system-enforced CPU/memory limits and a kill/restart policy. Process isolation
is not implemented by this demo task.

The original T04 one-worker policy was intentionally conservative. T06 replaces it with the configured bounded worker count. The current implementation uses a bounded internal hand-off buffer plus semaphore admission; the semaphore prevents the buffer from increasing the configured in-flight capacity.

## 11. T05 rendered output-size enforcement

`ExpressionTemplateRenderer` enforces `maxRenderedOutputLength` while assembling the final result. Literal template segments and expression results are counted together using Java `String.length()` units (UTF-16 code units). The renderer checks the remaining capacity before appending each segment and throws `RenderedOutputLimitException` if the next segment would exceed the configured maximum. Output exactly at the limit is accepted.

The implementation avoids constructing an oversized final output buffer. However, an expression result must first be converted to a Java `String` before its length can be checked; this control therefore does not prevent an oversized intermediate string from being allocated by an expression or its `toString()` implementation. The existing scalar-only context boundary and deny-all sandbox reduce exposure, but this is not a hard heap limit. Heap containment remains an operating-system/process-isolation concern.

### T05 coverage

- Literal-only output over the limit is rejected.
- Expression expansion over the limit is rejected.
- Combined literal and expression output is counted cumulatively.
- Output exactly at the configured limit is accepted.

## 12. Execution model documentation

The T04 bounded in-process execution flow, including worker availability, deadline handling, cancellation request, interruption, cooperative termination, stuck-worker behavior, and fail-closed rejection, is documented in [`EXECUTION-MODEL.md`](EXECUTION-MODEL.md). The diagram describes the current bounded-worker, bounded-admission model; it does not imply forcible thread termination or hard CPU/memory isolation.


## 13. T06 concurrent execution and state isolation

T06 introduces `maxConcurrentEvaluations` with a provisional default of **4**. The renderer constructs a fixed-size worker executor and a semaphore with the same capacity. A bounded internal queue absorbs only worker hand-off timing; the semaphore ensures that active plus queued operations never exceed `maxConcurrentEvaluations`. A new submission is rejected immediately when all admission permits are held. The worker count is bounded, not the CPU or heap consumed by each task. A task that ignores interruption retains its permit and worker until it actually exits.

Each `render` invocation creates a new JEXL `MapContext`, so variables from separate render calls are not intentionally shared. `RenderingContext` defensively copies supported nested maps/lists and exposes unmodifiable snapshots. Concurrent tests cover distinct values rendered through one renderer instance, snapshot independence from subsequent caller mutations, and rejection when configured worker capacity is exhausted.

The configured default of four is a PoC starting value, not a throughput or production capacity recommendation. It must be measured against representative workloads. Concurrency limiting does not establish per-evaluation CPU/memory quotas or protect the host process from four simultaneously expensive evaluations; process isolation remains necessary where hard containment is required.


## Resource exhaustion and recovery validation (JEXL-002-T07)

The executor is validated with controlled failure and recovery scenarios rather than destructive
resource-exhaustion tests. A failed callable must not poison a reusable worker. A cooperative timeout
must permit the worker to return to service. A non-cooperative task must continue to occupy its worker
slot after the caller times out; new submissions are rejected while capacity is unavailable. Once the
test-controlled task is released and exits, capacity must become reusable. Repeated short evaluations
are used to detect basic lifecycle regressions.

These tests do not establish maximum CPU time, heap allocation, native-memory usage, or operating-system
resource consumption. The test suite intentionally does not induce `OutOfMemoryError` or unbounded
thread creation. Reliable containment of hostile expressions requires a separate process boundary,
operating-system resource limits, and a supervisor capable of terminating and restarting the worker process.


## Template iteration budget (JEXL-004-T04)

Template rendering applies an aggregate `maxTemplateIterations` budget across all list iterations in one render. The default PoC value is 1,000. Each input list is independently bounded by `maxCollectionEntries` at the `RenderingContext` boundary; the aggregate counter prevents nested loops from multiplying those per-list limits without bound. The counter is shared across nested lists and loop traversals for one render, and is not shared across concurrent renders. The existing execution deadline and rendered-output limit remain independent safeguards.

The iteration budget is an in-process logical-work limit, not a hard CPU or memory ceiling. It counts iterator element advances through the renderer-provided list wrappers. It does not establish a bound on arbitrary JEXL expression cost or guarantee termination of non-cooperative work; existing process-isolation limitations remain applicable.
