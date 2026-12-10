# JEXL-002 Execution-Safety Report

**Project:** Standalone JEXL Expression Demo  
**Project version:** `0.5.0` (JEXL-002 completed)  
**Java:** 21  
**Apache Commons JEXL:** 3.7.1  
**Milestone:** JEXL-002 — Complexity and Resource Controls  
**Report increment:** JEXL-002-T08  
**Assessment:** JEXL-002 controls and regression tasks T01–T08 completed; not a certification of a secure in-process sandbox.

## 1. Executive summary

JEXL-002 adds input validation, lexical complexity checks, bounded rendered output, deadline-based execution, bounded concurrency, and controlled recovery tests. The project uses a deny-by-default JEXL configuration established in JEXL-001.

The implemented controls reduce accidental or straightforward resource abuse and prevent unbounded executor queue/thread growth. They do **not** provide hard per-evaluation CPU or heap limits, nor can they guarantee forced termination of arbitrary non-cooperative Java computation running inside the same JVM.

For untrusted expressions requiring strong availability guarantees, the recommended architecture is a separately supervised worker process/container with operating-system CPU, memory, process and wall-clock limits, plus kill/restart and bounded IPC. The current demo does not implement that process boundary.

## 2. Acceptance-criteria assessment

| Agreed acceptance criterion | Evidence in this increment | Assessment |
|---|---|---|
| Input limits are enforceable | Source length, context size/count/depth/collection limits, lexical complexity checks and rendered output limit | Implemented in-process; measurement semantics and limits are documented |
| Resource-intensive expressions fail safely | Complexity pre-validation, bounded executor admission, deadline, cancellation request and rejection when capacity is occupied | Partial containment only; CPU/heap use is not hard-bounded |
| Shared application state remains unaffected | Per-render JEXL context, immutable defensive context snapshot, concurrency and recovery tests | Covered by automated tests; no general guarantee for arbitrary mutable objects outside accepted context types |
| Execution timeout behavior is documented and tested | Bounded execution model, timeout/cancellation tests, recovery tests and execution/recovery Mermaid flowcharts | Caller deadline and interruption behavior tested; forced termination is not guaranteed |
| Process-isolation limitations are explicit | This report and resource-control/execution-model documentation | Documented; process isolation remains future work |

## 3. Implemented controls and provisional defaults

| Control | Default | Enforcement/meaning | Important limitation |
|---|---:|---|---|
| `maxExpressionLength` | 4,096 | Per expression source, checked before compilation | Does not estimate runtime cost |
| `maxContextVariables` | 50 | Top-level variable count | Does not cap all JVM memory used by values before they are supplied |
| `maxContextStringLength` | 4,096 | Java `String.length()` units for accepted context strings/keys | UTF-16 code units, not Unicode code points or encoded bytes |
| `maxContextNestingDepth` | 8 | Nested map/list containers | Applies to accepted context structure |
| `maxCollectionEntries` | 100 | Entries in each accepted map/list | Not a heap quota |
| `maxExpressionNestingDepth` | 16 | Lexical delimiter nesting | Lexical guard, not AST cost analysis |
| `maxExpressionTokens` | 256 | Lexically counted tokens | Not a runtime operation count |
| `maxExpressionOperators` | 64 | Lexically counted operators | Not a CPU cost model |
| `maxRenderedOutputLength` | 16,384 | Cumulative rendered Java string length | An expression result may allocate an intermediate string before its size is checked |
| `executionTimeout` | 250 ms | Caller wait deadline per expression evaluation | Timeout does not forcibly stop non-cooperative computation |
| `maxConcurrentEvaluations` | 4 | Maximum admitted in-flight operations; bounded internal hand-off buffer | A stuck task retains its admission permit until it exits |

These are PoC defaults, not production sizing recommendations. They require representative workload measurement before use as operational service limits.

## 4. Execution and cancellation model

1. The renderer validates expression source and lexical complexity before compilation.
2. An evaluation is submitted to a bounded worker executor.
3. If all admission permits are held, submission is rejected. A bounded internal hand-off buffer exists only to absorb worker lifecycle timing; it cannot increase the configured in-flight capacity.
4. The caller waits for the configured deadline.
5. On timeout, the caller receives a controlled timeout outcome and the executor requests cancellation using interruption.
6. If the task cooperates, the worker can become available again.
7. If the task ignores interruption, it can continue consuming CPU/heap and occupy its worker slot. New submissions are rejected when no worker is available.

The full Mermaid flowchart and explanatory notes are maintained in [`EXECUTION-MODEL.md`](EXECUTION-MODEL.md).

## 5. Recovery behaviour and failure handling

The following flow distinguishes recovery of the caller request from recovery of the worker that was executing it. Returning a timeout to the caller does not mean the evaluation has stopped or that its resources have been reclaimed.

```mermaid
flowchart TD
    A[Receive evaluation request] --> B[Validate expression and context limits]
    B --> C{Validation passed?}
    C -->|No| X[Reject request safely]
    C -->|Yes| D[Acquire bounded worker]
    D --> E{Worker available?}
    E -->|No| R[Reject: capacity unavailable]
    E -->|Yes| F[Start evaluation and caller deadline]
    F --> G{Evaluation completes before deadline?}
    G -->|Yes| H{Evaluation successful?}
    H -->|Yes| I[Return result; worker becomes reusable]
    H -->|No| J[Return sanitized evaluation failure; worker becomes reusable]
    G -->|No| K[Return timeout; request cancellation by interruption]
    K --> L{Does the task actually exit?}
    L -->|Yes| M[Worker becomes reusable]
    L -->|No| N[Worker remains occupied]
    N --> O{Any worker capacity remains?}
    O -->|Yes| P[Continue accepting within remaining capacity]
    O -->|No| Q[Reject new evaluations; bounded admission remains full]
    P --> S[Occupied worker becomes reusable only after task exits]
    Q --> S
    S --> T[Resume normal bounded admission]
```

**Recovery stages**

1. **Request recovery:** The caller receives a controlled timeout or rejection response. This protects the caller's wait but does not terminate computation.
2. **Worker recovery:** Interruption is a cancellation request. A worker is reusable only after its task has actually exited; a non-cooperative task continues to occupy its worker.
3. **Capacity recovery:** Remaining worker slots can continue serving requests. If all slots are occupied, new requests are rejected because all configured admission permits remain held. The internal hand-off buffer is bounded and does not increase the admitted in-flight count. Capacity returns as occupied tasks eventually exit.
4. **Process recovery:** The in-process demo cannot safely kill a non-cooperative Java thread. Where hard termination and resource reclamation are required, an external supervisor must terminate and restart an isolated worker process/container under OS-enforced limits. This is a future architecture, not an implemented automatic recovery path.

The flow is consistent with the detailed execution model in [`EXECUTION-MODEL.md`](EXECUTION-MODEL.md). It does not imply that `Future.cancel(true)` proves task termination.

## 6. Test evidence and verification status

The project owner has confirmed that `mvn clean test` passed for JEXL-002 T01 through T07. T08 consolidates the evidence and report; the complete suite must be run once more against the T08 archive before the milestone is closed.

The regression suite includes:

- Resource configuration validation.
- Expression source and context input boundaries.
- Lexical nesting/token/operator limits.
- Normal completion, timeout and interruption behavior.
- Bounded worker concurrency and rejection at capacity.
- Per-render state isolation and defensive context snapshots.
- Rendered output boundary checks.
- Controlled worker recovery after exceptions and cooperative/non-cooperative timeout scenarios.
- Existing JEXL-001 security regression tests.

Tests deliberately avoid destabilizing the test JVM through unbounded thread creation or deliberate heap exhaustion. Passing these tests demonstrates the tested behaviors; it does not prove hard resource containment.

## 7. Explicit process-isolation requirements

A separate process boundary is required when the threat model demands reliable containment of hostile or non-cooperative expressions. A future isolated-worker design should consider:

- A supervised worker process or container, not merely another thread or executor.
- OS-enforced CPU quota and memory limit.
- Wall-clock deadline enforced by the supervisor, followed by process termination.
- Bounded request/response sizes and bounded IPC queues.
- Restricted filesystem, network, environment and OS identity.
- Worker recycling, health checks, crash handling and controlled restart.
- Per-tenant or per-trust-domain isolation where required.

No such process isolation is implemented by JEXL-002 v0.5.0 unless a later approved task adds it.

## 8. Logging and operational diagnostics recommendation

For this standalone demo, structured operational logging is useful for observing evaluation acceptance, completion, rejection, timeout and recovery. Recommended direction:

- Use SLF4J as the logging API and Log4j2 as the implementation/backend.
- Lombok `@Slf4j` may be used as a compile-time convenience for logger declarations; it is optional and does not provide logging by itself.
- Do not log expression source, rendered content, context values, credentials or arbitrary exception payloads that may contain user data.
- Prefer structured fields such as correlation/evaluation ID, outcome, elapsed time, configured deadline, worker capacity and sanitized failure category.
- Keep logging failures from changing evaluation outcomes.

These logging dependencies and code changes are **not included in this T08 increment**. They should be introduced as a separately reviewed change so the dependency graph and logging configuration are explicit and testable.

## 9. Final assessment

JEXL-002 meets its stated demo-level objective of introducing enforceable input/output checks, lexical complexity guards, bounded executor admission, documented deadline/cancellation behavior, state-isolation tests and explicit process-isolation limitations.

It does not establish that arbitrary untrusted expressions are safe to execute indefinitely inside the application JVM. Production adoption for hostile inputs remains unapproved pending a separately designed and validated process-isolation architecture, security review, workload testing and dependency review.

**JEXL-002-T08 status:** Passed — project owner confirmed local `mvn clean test` against the complete T08 recovery-flowchart archive. JEXL-002 is closed and released as v0.5.0.


## Logging diagnostics (JEXL-002.1)

The follow-on logging foundation uses SLF4J with Log4j2 and Lombok `@Slf4j`. Operational diagnostics may record evaluation identifiers, input/output lengths, elapsed time, configured limits, cancellation-request outcomes, worker-capacity outcomes, and sanitized failure categories. Expression source, context values, rendered content, credentials, secrets, and exception messages are excluded from application-authored log events. Logging is not a security boundary and does not change the execution containment limitations described above. See `docs/LOGGING.md`.
