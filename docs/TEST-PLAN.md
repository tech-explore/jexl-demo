# JEXL PoC — Consolidated Test Plan

**Project version:** `0.6.0`  
**JEXL version:** Apache Commons JEXL 3.7.1  
**Runtime:** Java 21  
**Current validation milestone:** JEXL-004 T05 — Deterministic rendering (implementation delivered; owner verification pending)  
**JEXL-001 status:** T01–T09 passed based on project-owner execution confirmation.  
**JEXL-002 status:** T01–T08 passed based on project-owner execution confirmation.
**JEXL-002.1 status:** Implementation delivered; project-owner regression verification pending.

## 1. Purpose and execution

This plan records the current functional and security regression coverage and separates completed JEXL-001 evidence from work deferred to later milestones.

Run the complete test suite from the project root:

```bash
mvn clean test
```

The project owner has confirmed successful execution of this command for JEXL-001 T01–T09 and JEXL-002 T01–T08, including the complete T08 recovery-flowchart archive. Maven was not available in the package-preparation environment, so this document records the owner's execution confirmation rather than an independent build result from that environment.

## 2. Gate A — Functional expression baseline

| ID | Scenario | Expected result | Current evidence/status |
| --- | --- | --- | --- |
| F-01 | Named scalar variable evaluation | Supplied value is evaluated | Covered by existing engine/demo tests; included in successful suite runs |
| F-02 | Boolean and conditional expressions | Deterministic expected result | Covered by existing engine/demo tests; included in successful suite runs |
| F-03 | Arithmetic and comparison | Correct result | Covered by existing engine/demo tests and T09 baseline; passed in confirmed suite runs |
| F-04 | String composition and regular-expression behavior | Expected supported result | Covered by existing engine tests; included in successful suite runs |
| F-05 | Template interpolation harness | Expected interpolation behavior | Covered by `ExpressionTemplateRendererTest`; included in successful suite runs |
| F-06 | Nested map/list expression access | Denied under current deny-all sandbox | Explicitly asserted in T06; passed in confirmed suite runs |
| F-07 | Approved custom function registry | Only explicitly registered functions callable | Not implemented; deferred to JEXL-003 |
| F-08 | JXLT/template composition suitability | Suitability demonstrated | Not yet validated; planned for later epic work |

## 3. Gate B — JEXL-001 security validation

All tasks below are recorded as passed based on the project owner's successful `mvn clean test` confirmations for the corresponding delivered increments.

| Task | Test class/document | Coverage summary | Status |
| --- | --- | --- | --- |
| T01 — Sandbox configuration review | `docs/SECURITY-CONFIGURATION-REVIEW.md` | Reviews `JexlPermissions.NONE`, `JexlSandbox(false)`, strict/silent/debug settings, context boundary, observed denials and limitations | Passed — owner confirmed |
| T02 — Reflection restrictions | `ReflectionRestrictionsTest.java` | Chained `getClass()`/metadata probes and reflection attempts through scalar and nested values | Passed — owner confirmed |
| T03 — Class resolution and construction | `ClassResolutionAndConstructionTest.java` | Class namespace resolution and constructor expressions; parse-time or evaluation-time rejection is accepted | Passed — owner confirmed |
| T04 — Static access restrictions | `StaticAccessRestrictionsTest.java` | Static Java method and field access probes | Passed — owner confirmed |
| T05 — Namespace restrictions | `NamespaceRestrictionsTest.java` | Unregistered system/runtime/framework/service/filesystem/network namespace probes | Passed — owner confirmed |
| T06 — Object/property access | `ObjectPropertyAccessRestrictionsTest.java` | Rejects JavaBeans, records, platform objects and non-string map keys; confirms nested map/list member access is denied | Passed — owner confirmed |
| T07 — Collection access | `CollectionAccessRestrictionsTest.java` | List indexing/methods, map lookup/introspection and chained collection access | Passed — owner confirmed |
| T08 — Context exposure | `ContextObjectExposureRestrictionsTest.java` | Rejects application/security/request/session/infrastructure objects, including nested values; validates explicit scalar context boundary and copying | Passed — owner confirmed |
| T09 — Consolidated regression | `SecurityRegressionBaselineTest.java` | Retains supported arithmetic/comparison, scalar reflection/method denial, collection method denial, context-boundary rejection and static-access denial | Passed — owner confirmed |

### 3.1 Denial assertion rules

JEXL may deny an operation at different stages depending on syntax and engine configuration:

- **Parse/feature rejection:** expression compilation rejects unsupported syntax or features.
- **Evaluation rejection:** expression evaluation throws a JEXL exception.
- **Null denial result:** a sandbox-denied operation evaluates to `null` for the specific probe.

Tests must account for the observed denial mode of each expression. They must not assume every denial throws an exception. A restricted operation returning an unexpected non-null result is a test failure.

### 3.2 Current data-access policy

`RenderingContext` accepts only its explicitly supported scalar and recursively validated data structures. Arbitrary Java application objects are rejected at the context boundary.

Although nested maps and lists may be supplied as data, the current `JexlSandbox(false)` profile does not allow expression-level property/index access to their members. T06 explicitly verifies that `recipient.displayName`, `labels[0]`, and related probes are denied. Do not add broad map/list accessor permissions as a test-only workaround. Any future accessor allowlist requires a separate security decision and dedicated tests.

## 4. Gate C — Resource controls (JEXL-002)

These scenarios are not covered by completion of JEXL-001 and remain open for the next milestone.

| ID | Scenario | Required evidence | Status |
| --- | --- | --- | --- |
| R-01 | Maximum expression source length | Oversized input rejected before evaluation | Planned — JEXL-002 |
| R-02 | Maximum rendered output | Oversized output rejected or bounded | Planned — JEXL-002 |
| R-03 | Expensive/complex expression | Evaluation cost bounded | Planned — JEXL-002 |
| R-04 | Long-running expression | Safely terminated or isolated | Planned — JEXL-002 |
| R-05 | Deep/nested expression | Predictable bounded behavior | Planned — JEXL-002 |
| R-06 | Concurrent evaluation | No shared mutable state or cross-request leakage | Planned — JEXL-002 |

## 5. Gate D — Integration, tenant isolation and production readiness

| ID | Scenario | Required evidence | Status |
| --- | --- | --- | --- |
| I-01 | Java 21 compatibility | Build and test suite pass | Verified by owner for current suite |
| I-02 | Spring Boot 4.0.6 integration | Isolated integration tests and dependency review | Deferred; not part of standalone PoC tasks T01–T09 |
| I-03 | Engine abstraction/replacement | Alternate evaluator can implement the boundary | Deferred |
| I-04 | Snapshot/retry consistency | Retry uses accepted rendered content without re-evaluation | Deferred to notification architecture/integration work |
| I-05 | Determinism | Same engine version and input produce the defined output | Further validation required |
| I-06 | Dependency/license/security review | Reviewed and recorded evidence | Outstanding |
| I-07 | Tenant context isolation | No cross-context data access under concurrent use | Planned for later JEXL validation |
| I-08 | Process isolation decision | Documented decision if in-process resource controls are insufficient | Outstanding |

## 6. JEXL-001 exit assessment

**JEXL-001 task completion:** T01–T09 passed based on project-owner execution confirmations.

This closes the defined JEXL-001 task list only. It does not close the broader JEXL evaluation epic and does not authorize production use. The following remain necessary before a production recommendation:

- Demonstrated expression/resource limits and safe timeout/termination behavior.
- Additional adversarial testing and review of the JEXL security model.
- Tenant/concurrency isolation evidence.
- Approved function registry and template composition/output-safety work where required.
- Integration, performance, dependency/license and operational review.
- A documented final engine recommendation with residual risks.

## 7. Evidence discipline

Record the following for every new security probe:

1. Exact expression and JEXL version.
2. Engine configuration and sandbox profile.
3. Supplied context variable names and value types (avoid logging sensitive values).
4. Whether rejection occurred during parsing, feature validation, or evaluation.
5. Returned value or exception type/message, sanitized as necessary.
6. Test result and execution environment.

A passing test proves only the behavior of the specific probe under the recorded configuration. It must not be generalized into a claim that the complete expression engine is a secure sandbox.


## 8. JEXL-002 — Complexity and Resource Controls

### 8.1 T01 — Resource-control configuration and limits

| Test | Scenario | Expected result | Status |
| --- | --- | --- | --- |
| RC-CFG-01 | Default resource profile | Provisional values match the documented design | Passed — owner confirmed |
| RC-CFG-02 | Non-positive numeric limits | Configuration construction fails | Passed — owner confirmed |
| RC-CFG-03 | Zero execution timeout | Configuration construction fails | Passed — owner confirmed |

T01 tests only the immutable configuration contract. It does not prove enforcement.
Expression/context limits are assigned to T02, complexity controls to T03, timeout
behavior to T04, and output limits to T05. See
`RESOURCE-CONTROL-DESIGN.md` for provisional values
and the distinction between a caller deadline and actual computation termination.


## 7. JEXL-002 — Complexity and Resource Controls

### 7.1 T01 — Configuration contract

`ResourceControlConfigTest` verifies provisional defaults and rejection of non-positive configuration values. T01 was confirmed passed by the project owner.

### 7.2 T02 — Expression source and context input limits

`ResourceInputLimitsTest` verifies:

- Expression source at the configured maximum is accepted.
- Expression source above the maximum is rejected before JEXL compilation.
- Top-level context variable count is bounded.
- Individual string values and variable/map keys are bounded.
- Each map/list collection is bounded by its entry limit.
- Recursive map/list nesting is bounded.

The implementation uses `IllegalArgumentException` for rejected input. The limits are configurable through `ResourceControlConfig`; the default values remain provisional and are not performance-validated. T02 passed — project owner confirmed successful local `mvn clean test`.

### 7.3 Remaining JEXL-002 tasks

T01–T06 have been confirmed passed by the project owner. T07 resource exhaustion/recovery is implemented and awaiting local Maven verification; T08 execution-safety report remains open. Passing T02 does not establish a CPU or memory ceiling and does not guarantee termination of hostile computation.

### JEXL-002-T03 — Expression complexity and nesting

T03 passed — project owner confirmed successful local `mvn clean test`.

Automated coverage validates within-limit acceptance and rejection above configured nesting,
token and operator limits; operator-like characters inside quoted strings are ignored; and the
renderer applies validation before JEXL compilation. The validator also rejects unbalanced
expression delimiters and unterminated string literals. These tests establish the lexical guard's
behavior only; they do not prove bounded CPU time, heap consumption, or forced termination.


### 8.4 T04 — Execution deadline, timeout and cancellation

`BoundedExpressionExecutorTest` covers successful completion within the deadline, timeout
reporting, interruption delivery to a cooperative task, fail-closed rejection while a prior
task ignores interruption, and rejection of a non-positive deadline. The executor uses a bounded daemon-worker pool and a zero-capacity handoff queue; it does not create replacement workers while
a stuck task occupies the worker.

**Verification status:** passed — project owner confirmed local `mvn clean test`. These tests
validate the executor contract with controlled callables. They do not prove that every JEXL
expression responds to interruption or that arbitrary CPU/heap consumption can be stopped.

## JEXL-002-T05 — Rendered output-size limits

| Test | Expected result |
| --- | --- |
| Output exactly at configured limit | Accepted |
| Literal template output exceeds limit | `RenderedOutputLimitException` |
| Expression expansion exceeds limit | `RenderedOutputLimitException` |
| Combined literal and expression output exceeds limit | `RenderedOutputLimitException` |

The limit is measured in Java `String.length()` units (UTF-16 code units). The renderer checks each literal or evaluated segment before appending it to the final output. This prevents oversized final-output accumulation, but does not prevent an oversized intermediate `String` from being created before its length is checked.

See `EXECUTION-MODEL.md` for the T04 execution flowchart and timeout/cancellation limitations.


## JEXL-002-T06 — Concurrent execution and state isolation

| Test | Scenario | Expected result |
| --- | --- | --- |
| CONC-01 | Four concurrent renders through one renderer with distinct contexts | Each result contains only its own request value |
| CONC-02 | Mutate caller-owned source maps/lists after `RenderingContext` construction | Accepted context snapshot remains unchanged |
| CONC-03 | Attempt mutation through context snapshot and nested collections | Mutation is rejected as unmodifiable |
| CONC-04 | Submit work beyond configured worker capacity while all workers are occupied | Additional work is rejected; no waiting queue accumulates |

`maxConcurrentEvaluations` is configurable and defaults provisionally to four. The executor uses a fixed maximum worker count and zero-capacity handoff queue. These tests validate admission bounds and context isolation; they do not establish per-task CPU/memory ceilings, immunity from JVM-wide resource exhaustion, or hard termination of non-cooperative expressions. T06 passed — project owner confirmed successful local `mvn clean test`.


### JEXL-002-T07 — Resource exhaustion and recovery

`ResourceExhaustionRecoveryTest` uses controlled tasks and latches to validate executor recovery
without deliberately exhausting the test JVM:

| Test | Scenario | Expected result |
| --- | --- | --- |
| REC-01 | Evaluation throws an application exception | Worker remains reusable |
| REC-02 | Timed-out task cooperates with interruption | Task exits and worker capacity recovers |
| REC-03 | Timed-out task ignores interruption until a test latch is released | Capacity remains unavailable; submissions are rejected; capacity recovers after task exit |
| REC-04 | Repeated short evaluations | All evaluations complete within configured worker capacity |

These are deterministic executor-lifecycle tests, not proof of a hard CPU or heap ceiling. The suite
does not intentionally trigger `OutOfMemoryError`, exhaust operating-system threads, or run an
unbounded CPU loop. Such tests could destabilize the test JVM and cannot establish reliable in-process
containment. Hard resource ceilings and forced recovery for hostile workloads require process isolation
and operating-system controls.

**Verification status:** implemented; project owner confirmed successful `mvn clean test` execution for the T08 archive.


## JEXL-002-T08 — Execution-safety report and final regression

The T08 report is maintained in `EXECUTION-SAFETY-REPORT.md`. It assesses all agreed acceptance criteria, lists controls and known limitations, and distinguishes in-process best-effort timeout/cancellation from hard process-level containment.

| Validation area | Evidence | Final status |
| --- | --- | --- |
| Input limits | `ResourceInputLimitsTest`, `ResourceControlConfigTest` | Passed — owner confirmed earlier task runs |
| Expression complexity | `ExpressionComplexityValidatorTest` | Passed — owner confirmed earlier task runs |
| Timeout/cancellation | `BoundedExpressionExecutorTest` | Passed — owner confirmed earlier task runs |
| Output limits | `RenderedOutputLimitTest` | Passed — owner confirmed earlier task runs |
| Concurrency/state isolation | `BoundedExpressionExecutorConcurrencyTest`, `ConcurrentExecutionIsolationTest` | Passed — owner confirmed earlier task runs |
| Recovery | `ResourceExhaustionRecoveryTest` | Passed — owner confirmed T07 |
| Full regression | `mvn clean test` | Passed — project owner confirmed against T08 archive |

A passing suite validates the implemented scenarios; it does not demonstrate hard CPU/heap limits or forced termination of non-cooperative code. Process isolation remains explicitly outside this increment.


## 7. Gate E — Logging foundation (JEXL-002.1)

| ID | Scenario | Expected result | Evidence |
| --- | --- | --- | --- |
| L-01 | SLF4J provider selection | Log4j2 is the active SLF4J provider | `LoggingFoundationTest.log4j2IsTheActiveSlf4jProvider` |
| L-02 | Runtime configuration discovery | `log4j2.xml` is present on the runtime classpath | `LoggingFoundationTest.log4j2ConfigurationIsOnTheRuntimeClasspath` |
| L-03 | Timeout and capacity diagnostics | Safe outcome and cancellation metadata are logged | `BoundedExpressionExecutor` logging paths; manual verification |
| L-04 | Renderer lifecycle diagnostics | Evaluation ID, lengths, outcome duration and safe rejection reason are logged | `ExpressionTemplateRenderer` logging paths; manual verification |
| L-05 | Sensitive-data exclusion | Expression source, context values, rendered output, credentials and exception messages are not included in application-authored log events | Code review and manual log inspection |
| L-06 | Regression | Existing functional, security, resource and recovery tests remain unchanged and pass | `mvn clean test` |

Logging must remain observational: logger configuration or output must not alter expression results, timeout handling, or recovery behaviour.


## JEXL-003 — Compilation and cache validation

- Verify valid expressions pass syntax validation without evaluation.
- Verify malformed syntax returns `JEXL_SYNTAX_INVALID` without exposing source text.
- Verify compiled expressions are reused from cache.
- Verify LRU eviction keeps cache size at or below configured capacity.
- Verify zero capacity disables caching.
- Verify concurrent compilation is serialized and deduplicated.
- Verify existing expression length and lexical complexity limits still apply before compilation.
- Run the full suite with `mvn clean test`; this release archive has not been independently verified by the assistant's environment.

## JEXL-004 — Template composition (target 0.8.0)

| Task | Coverage introduced | Status |
| --- | --- | --- |
| T01 | JXLT capability, security and resource-control assessment; approved JXLT decision | Documented |
| T02 | Static text, multiple `${...}` expressions, expression composition, expression validation, bounded output writer | Passed — owner confirmed `mvn clean test` |
| T03 | If/else, nested conditions, boolean conditions, malformed directives, missing/invalid condition behavior, directive allowlist | Passed — owner confirmed `mvn clean test` |
| T04 | Simple/nested iteration, empty/missing collections and aggregate iteration limits | Passed — owner confirmed `mvn clean test` |
| T05 | Determinism, context immutability and stable rendered snapshots | Delivered — owner verification pending |
| T06 | Pebble fallback evaluation only if JXLT fails an acceptance criterion | Conditional/deferred |

Run the full regression suite with `mvn clean test`. T02 must not be considered closed until the project owner confirms the complete suite passes locally. The assistant packaging check does not substitute for Maven execution.


## JEXL-004 T02 regression coverage

- Verify embedded expressions are complexity-validated before JXLT compilation.
- Verify expression-length limits apply to each embedded expression, preserving the established boundary behavior.
- Verify static template text is not incorrectly counted as expression source.
- Verify rendered output limits apply during writes and surface `RenderedOutputLimitException` rather than JXLT wrapper exceptions.
- Verify interpolation and static text composition continue to use the isolated context and bounded execution executor.
- Verify only the T03 conditional directive subset is accepted; iteration and all other directives remain rejected.


## JEXL-004 T03 conditional-section coverage

- Verify true conditions select the `if` branch and false conditions select the `else` branch.
- Verify nested conditional sections render the expected branch.
- Verify boolean condition variables are evaluated using the configured strict JEXL engine.
- Verify missing condition variables fail predictably rather than silently rendering as empty text.
- Verify malformed condition expressions are rejected during template compilation.
- Verify unmatched `if`/`endif`, unmatched `else`, and duplicate `else` directives are rejected before JXLT compilation.
- Verify unsupported directives, including iteration, remain rejected until T04.
- Verify condition expressions are subject to the configured expression-length and lexical-complexity limits.
- Verify the existing sandbox, bounded execution deadline, bounded output writer, and T02 interpolation behavior remain unchanged.
- Run the complete regression suite with `mvn clean test`; T03 is not complete until the project owner confirms success.


## JEXL-004 T04 iteration coverage

- Verify simple list iteration with deterministic item ordering.
- Verify nested list iteration and one aggregate counter shared across nesting levels.
- Verify empty collections produce no iteration body output.
- Verify missing collections fail predictably under strict JEXL evaluation.
- Verify malformed, unmatched and unsupported directives are rejected before template compilation.
- Verify the configured aggregate `maxTemplateIterations` limit is enforced across nested loops and surfaces `TemplateIterationLimitException`.
- Verify each input collection remains bounded by `maxCollectionEntries`.
- Verify rendered-output limits and execution deadlines remain active during iteration.
- Verify context values are copied/frozen and renderer wrappers do not mutate caller-owned collections.
- Run the complete regression suite with `mvn clean test`; T04 was closed after the project owner confirmed success against the scoped-rendering package.


## JEXL-004 — Template composition validation

### T04 — Conditional and list iteration

The renderer uses a controlled template node tree for text, conditional sections, and list iteration. Each iteration receives a child rendering context; nested loops share one aggregate iteration counter. The implementation continues to use the restricted JEXL engine for expression evaluation and the bounded executor/output writer for execution controls.

T04 is **passed** based on the project owner's confirmation that the complete Maven test suite passed against the scoped-rendering correction package. T05 adds determinism, defensive snapshot and stable-output regression coverage; owner verification is pending.


## JEXL-004 T05 deterministic-rendering coverage

- Verify identical template source and immutable context inputs produce identical output across repeated renders.
- Verify `RenderingContext` takes a defensive snapshot of caller-owned maps and nested lists/maps at construction time.
- Verify rendering does not mutate caller-owned collections or the immutable context snapshot.
- Verify exposed context maps/lists reject mutation attempts.
- Verify a previously returned rendered-content `String` remains unchanged when a later template version is rendered. The caller is responsible for persisting that returned value as the delivery snapshot.
- Verify the existing T01–T04 functional, security, sandbox, deadline, iteration-budget and output-limit tests remain green.
- Run the complete regression suite with `mvn clean test`; T05 is not complete until the project owner confirms success.

## 10. JEXL-005 — Output encoding and content safety

### JEXL-005-T01 — Supported content formats

Approved policy: primary output formats are `TEXT` and `HTML`; plain text and HTML are the supported authoring formats; Markdown authoring, XML, and JSON are deferred. Email may carry HTML and plain-text alternatives. CSS is restricted to static styling in trusted HTML templates. JavaScript and dynamic CSS/raw HTML interpolation are unsupported.

### JEXL-005-T02 — HTML output encoding

| ID | Scenario | Expected result | Test evidence/status |
| --- | --- | --- | --- |
| H-01 | HTML special characters in text node | `&`, `<`, `>` encoded; trusted static tags retained | `HtmlOutputEncodingTest` — added; owner verification pending |
| H-02 | User-supplied markup/script-like text | Rendered as text, not executable markup | `HtmlOutputEncodingTest` — added; owner verification pending |
| H-03 | Quotes and injection payload in quoted attribute | Quotes and delimiters encoded | `HtmlOutputEncodingTest` — added; owner verification pending |
| H-04 | Dynamic value in unquoted attribute | Rendering rejected | `HtmlOutputEncodingTest` — added; owner verification pending |
| H-05 | Dynamic value in script/style context | Rendering rejected | `HtmlOutputEncodingTest` — added; owner verification pending |
| H-06 | HTTPS URL with query parameters | URL accepted and attribute-encoded | `HtmlOutputEncodingTest` — added; owner verification pending |
| H-07 | `javascript:` and `data:` URL schemes | Rendering rejected | `HtmlOutputEncodingTest` — added; owner verification pending |
| H-08 | Legacy `render(...)` behavior | Existing plain-text behavior unchanged | `HtmlOutputEncodingTest` — added; owner verification pending |

**Verification limitation:** Maven was unavailable during package preparation. Run `mvn clean test`; do not treat ZIP integrity as test evidence. The HTML context detector is a constrained lexical recognizer, not a full HTML parser. The output-safety report records the limitations and production caveats.


### JEXL-005-T03 — Plain-text output handling

| ID | Scenario | Expected result | Test evidence/status |
| --- | --- | --- | --- |
| P-01 | Dynamic value contains HTML-looking markup and script-like text | Characters are preserved literally; no HTML escaping is applied | `PlainTextOutputHandlingTest` — added; owner verification pending |
| P-02 | Static template contains LF, CRLF and trailing newline | Newline sequence and trailing newline are preserved exactly | `PlainTextOutputHandlingTest` — added; owner verification pending |
| P-03 | Dynamic value contains embedded LF/CRLF and special characters | Value is preserved exactly | `PlainTextOutputHandlingTest` — added; owner verification pending |
| P-04 | Compare legacy `render(...)` with explicit `renderPlainText(...)` | Outputs are identical | `PlainTextOutputHandlingTest` — added; owner verification pending |

Plain-text rendering does not itself control downstream browser interpretation. Callers must use a `text/plain` media type and must not embed the result as trusted HTML. Run the complete regression suite with `mvn clean test`; T03 remains pending until the project owner confirms success.

### JEXL-005-T04 — Untrusted variable context coverage

| ID | Scenario | Expected result | Test evidence/status |
| --- | --- | --- | --- |
| U-01 | Untrusted markup/script-like value in an HTML text node | Value is encoded and emitted as text | `HtmlUntrustedInputContextTest` — added; owner verification pending |
| U-02 | Untrusted quote/delimiter payload in a quoted attribute | Attribute metacharacters are encoded; payload cannot terminate the quoted value | `HtmlUntrustedInputContextTest` — added; owner verification pending |
| U-03 | Untrusted HTTPS URL with query parameters | URL passes current scheme validation and query ampersands are attribute-encoded | `HtmlUntrustedInputContextTest` — added; owner verification pending |
| U-04 | Untrusted `javascript:` URL | Rendering is rejected | `HtmlUntrustedInputContextTest` — added; owner verification pending |
| U-05 | Untrusted value in selected conditional text and attribute contexts | Context-specific encoding remains active inside selected branch | `HtmlUntrustedInputContextTest` — added; owner verification pending |
| U-06 | Unsafe URL in selected conditional branch | Rendering is rejected by URL validation | `HtmlUntrustedInputContextTest` — added; owner verification pending |

The task adds regression coverage only; it does not broaden supported HTML contexts or make the lexical context recognizer a complete HTML parser. Run the complete suite with `mvn clean test`. T04 remains pending until the project owner confirms success.


### JEXL-005-T05 — Output sanitization boundaries

| ID | Scenario | Expected result | Test evidence/status |
| --- | --- | --- | --- |
| S-01 | Dynamic markup-like value in supported HTML text context | Encoded as data; no sanitizer behavior is implied | `OutputSanitizationBoundaryTest` — added; owner verification pending |
| S-02 | Dangerous markup authored statically in trusted template | Preserved unchanged; report explicitly identifies template source as trusted | `OutputSanitizationBoundaryTest` — added; owner verification pending |
| S-03 | Dynamic interpolation in script or event-handler context | Rendering rejected, not sanitized | `OutputSanitizationBoundaryTest` — added; owner verification pending |
| S-04 | Unsafe URL scheme | Rendering rejected, not rewritten or sanitized | `OutputSanitizationBoundaryTest` — added; owner verification pending |
| S-05 | Rendering fails after earlier literal content | Caller receives failure; no partial rendered string is returned | `OutputSanitizationBoundaryTest` — added; owner verification pending |

Policy: no HTML sanitizer or limited-HTML allowlist is implemented in this PoC. Encoding applies to dynamic values in supported contexts; sanitization of markup is a separate, deferred capability. Static template HTML is trusted input and is not sanitized. Any future rich-HTML feature requires a separately approved sanitizer and explicit allowlist policy. Run `mvn clean test`; T05 is not complete until the project owner confirms success.


## JEXL-006 — Tenant-context isolation

# Tenant Context Isolation Regression Tests
## 1. Objective
Verify that tenant-like request values remain independent when compiled expressions and rendering infrastructure are reused.
The tests cover:
- Independent JEXL evaluation contexts.
- Concurrent rendering with independent rendering inputs.
- Separate compiled-expression caches for separate compiler instances.
## 2. Test Class
`org.xplore.bluesky.poc.notification.rendering.TenantContextIsolationTest`
## 3. Test Cases
### 3.1 Shared Compiled Expression with Independent Evaluation Contexts
**Test method:** `sharedCompiledExpressionDoesNotShareEvaluationContextBetweenTenants`
**Purpose:** Verify that one compiled expression can be reused with independent evaluation contexts without sharing tenant-specific values.
**Test setup:**
- Create one `ExpressionCompiler`.
- Compile `tenantLabel + ':' + userLabel`.
- Create two independent `MapContext` instances.
- Supply different tenant and user values.
**Expected results:**
- The first evaluation returns `tenant-A:Alice`.
- The second evaluation returns `tenant-B:Bob`.
- Recompiling the same expression through the same compiler returns the cached compiled expression.
- The compilation count remains one.
### 3.2 Concurrent Rendering with Independent RenderingContext Instances
**Test method:** `sharedRendererKeepsConcurrentTenantContextsIndependent`
**Purpose:** Verify that concurrent rendering operations through one shared renderer retain their own input values.
**Test setup:**
- Create one `ExpressionTemplateRenderer`.
- Configure a fixed thread pool with eight workers.
- Synchronize the worker start using `CountDownLatch`.
- Create eight rendering tasks.
- Each task creates its own `RenderingContext` with distinct tenant, principal and scope values.
- Each task invokes the shared renderer.
**Expected results:**
- All eight tasks complete successfully.
- Each output contains the values supplied by its own task.
- No task receives another task's tenant, principal or scope values.
Expected output pattern:
```javascript
tenant-0|user-0|scope-0
tenant-1|user-1|scope-1
tenant-2|user-2|scope-2
...
tenant-7|user-7|scope-7
```
### 3.3 Separate Compiler Cache Instances
**Test method:** `separateCompilersDoNotShareCacheEntries`
**Purpose:** Verify that independent compiler instances maintain separate compiled-expression cache entries.
**Test setup:**
- Create two `ExpressionCompiler` instances.
- Compile the same expression through each compiler.
**Expected results:**
- The compiled expression instances are not the same object.
- The first compiler has one cache entry.
- The second compiler has one cache entry.
## 4. Test Execution
Run the complete Maven test suite:
```javascript
mvn clean test
```
## 5. Acceptance Criteria
| ID | Acceptance criterion |
| --- | --- |
| TC-ISO-001 | One compiled expression can be evaluated with independent evaluation contexts. |
| TC-ISO-002 | Evaluation values supplied for one context do not appear in another context. |
| TC-ISO-003 | Concurrent rendering operations through one shared renderer retain independent rendering inputs. |
| TC-ISO-004 | Separate compiler instances maintain independent cache entries. |
| TC-ISO-005 | The complete Maven test suite passes. |
## 6. Scope Limitations
These tests verify in-process context and rendering isolation. They do not verify authentication, authorization, tenant-aware database access, cross-service context propagation or distributed tenant isolation.
Those capabilities require separate host-application and integration-level tests.