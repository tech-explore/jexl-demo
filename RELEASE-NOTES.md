# JEXL Demo — Consolidated Release Notes

**Project:** JEXL Demo  
**Project version:** 0.8.0 (JEXL-004 template composition — T04 working increment)  
**Java:** 21  
**Apache Commons JEXL:** 3.7.1  
**Maven coordinates:** `org.xplore.bluesky.poc:jexl-expression-demo:0.8.0` 
**Maven project version:** `0.8.0`
**Documentation release:** `0.8.19`
**Project directory:** `jexl-demo`

## 1. Baseline and packaging

The current documented baseline is the JEXL-006 implementation verified by the project owner using `mvn clean test` on the archive `jexl-demo-0.8.18-jexl-006-concurrent-test-fix.zip`.
Documentation release `0.8.19` records documentation reconciliation and the JEXL-007 design status. It does not represent a new Maven implementation release or claim additional implementation changes.
The Maven POM version remains `0.8.0`.
JEXL-007 design status:
| Work item | Status |
| --- | --- |
| JEXL-007.1 — Spring Boot Integration Architecture | Approved |
| JEXL-007.2 — Dependency Injection and Configuration Design | Approved v0.1 |
| JEXL-007.3 — Concurrent Execution Test Design | Approved v1.0 |
| JEXL-007.4 — Performance Benchmarking Strategy | Approved v0.2 |
| JEXL-007.5 — Resource and Scalability Validation | Pending |
| JEXL-007.6 — Integration and Regression Acceptance | Pending |
These statuses describe design approval and work-item progress. They do not imply that Spring Boot integration, concurrent integration tests, performance benchmarks or final acceptance have been completed.
The source reconciliation identified that `ExpressionTemplateRenderer` still calls `JexlEngine.createExpression()` directly in its evaluation and validation paths. The approved JEXL-007 design requires all expression compilation and validation to be delegated to `ExpressionCompiler`. This remains an implementation requirement.

## 2. JEXL-001 — Security validation baseline (T01–T09)

JEXL-001 established a deny-by-default candidate configuration and a finite automated security regression suite. All tasks T01–T09 were confirmed passed by the project owner through successful local `mvn clean test` runs.

### T01 — Sandbox configuration review

- Reviewed `JexlPermissions.NONE`, `JexlSandbox(false)`, strict/silent/debug settings, context exposure and observed denial behavior.
- Documented that the configuration is a candidate requiring further adversarial validation, not a complete sandbox certification.

### T02 — Reflection restrictions

- Added probes for chained `getClass()` access, class metadata, and reflection attempts through scalar and nested values.

### T03 — Class resolution and construction

- Added class namespace resolution and object-construction probes.
- Tests recognize parse-time/feature rejection as well as evaluation-time denial. Unsupported `new(...)` syntax can be rejected before evaluation.

### T04 — Static access restrictions

- Added static method and static field access probes using JEXL static-reference syntax.
- Restricted operations must not return a successful value.

### T05 — Namespace restrictions

- Added probes for unregistered system/runtime, framework/service, filesystem and network namespace names.

### T06 — Object and property access restrictions

- Added rejection probes for JavaBeans, records, platform objects and non-string map keys.
- Confirmed that accepting nested maps/lists as context data does not imply expression-level property/index access. Those accesses remain denied by the current deny-all sandbox.

### T07 — Collection access restrictions

- Added list indexing/method, map lookup/introspection and chained collection access probes.

### T08 — Context object exposure restrictions

- Added probes for application services, security principal/authentication objects, request/session-like objects, class loaders, threads and runtime objects.
- Added nested unsupported-object rejection, explicit scalar availability and defensive-copy checks.

### T09 — Consolidated security regression suite

- Added a focused regression class for supported arithmetic/comparison behavior and core security invariants.
- Detailed task-specific test classes remain in place; the consolidated suite is additive.

### JEXL-001 security behavior and limitations

- Denials may occur at parse/feature validation, evaluation exception, or a `null` denial result depending on the expression and engine configuration. Tests must reflect observed denial behavior and fail if a restricted operation unexpectedly succeeds.
- `RenderingContext` accepts only explicitly supported scalar values and recursively validated map/list data; arbitrary application objects are rejected.
- The engine retains `JexlPermissions.NONE` and `JexlSandbox(false)`. No broad map/list accessor permissions were introduced.
- The test suite is finite evidence for the tested probes. It is not proof of a complete sandbox and does not authorize production adoption.

## 3. JEXL-002 — Complexity and Resource Controls

JEXL-002 is the approved follow-on milestone. Its target release is v0.5.0; incremental task work is being developed against the frozen Maven version 0.4.0 baseline.

### T01 — Resource-control configuration contract

- Added immutable `ResourceControlConfig` with validated positive limits and positive execution timeout.
- Defined provisional defaults: expression source 4,096 characters; 50 top-level context variables; context nesting depth 8; 100 entries per collection; rendered output 16,384 characters; execution deadline target 250 ms.
- Documented that these defaults are engineering starting values, not performance-validated production limits.
- Documented that caller timeout, cancellation request, actual computation termination and resource reclamation are separate properties. In-process timeout does not guarantee hard CPU or memory containment.
- Project owner confirmed `mvn clean test` passed for T01.

### T02 — Expression source and context input limits

- Added enforcement of maximum expression source length before JEXL compilation.
- Added context limits for top-level variable count, individual string value/key length, recursive map/list nesting depth, and entries per individual collection.
- Added `maxContextStringLength` to `ResourceControlConfig`, with a provisional default of 4,096 Java UTF-16 code units (`String.length()`).
- Added configurable constructor overloads while retaining default-constructor behavior through `ResourceControlConfig.DEFAULT`.
- Input-limit violations are rejected with `IllegalArgumentException` before a `RenderingContext` is returned or an oversized expression is compiled.
- Added `ResourceInputLimitsTest` for boundary acceptance and over-limit rejection.
- Project owner confirmed `mvn clean test` passed for T02.

## 4. Configuration defaults and measurement semantics

| Setting | Default | Measurement/application |
| --- | --- | --- |
| `maxExpressionLength` | 4,096 | Each `${...}` expression source, Java `String.length()` units |
| `maxContextVariables` | 50 | Top-level context variable count |
| `maxContextStringLength` | 4,096 | Each context string value, variable name and nested map key |
| `maxContextNestingDepth` | 8 | Each nested map/list container; top-level scalar has depth zero |
| `maxCollectionEntries` | 100 | Each map or list independently |
| `maxRenderedOutputLength` | 16,384 | Final rendered output, Java `String.length()` units |
| `executionTimeout` | 250 ms | Caller deadline; hard termination not established |
| `maxConcurrentEvaluations` | 4 | Maximum simultaneous evaluation workers; zero queued waiters |

These values remain provisional until the relevant JEXL-002 tasks validate or revise them with test evidence.

## 5. Unchanged behavior and dependencies

- JEXL sandbox configuration remains deny-by-default: `JexlPermissions.NONE` and `JexlSandbox(false)`.
- No broad accessor allowlists have been added.
- Java 21 and JEXL 3.7.1 remain unchanged. Maven version was advanced to `0.5.0` after JEXL-002 T08 passed.
- No additional runtime dependencies have been introduced for T01/T02.

## 6. JEXL-002 final assessment

- T07 — Resource exhaustion and recovery tests: passed based on project-owner confirmation.
- T08 — Consolidated execution-safety report, recovery behaviour flowchart and final regression validation: passed based on project-owner confirmation.

See `docs/EXECUTION-SAFETY-REPORT.md` for the acceptance-criteria assessment, test evidence, provisional limits, timeout/cancellation semantics, process-isolation requirements and logging recommendation.

A successful input-limit test does not establish CPU/heap ceilings, execution termination, output bounds, concurrency isolation or process-level containment. Any requirement that cannot be reliably enforced in-process must be explicitly recorded as requiring process isolation.

## 7. Verification record

JEXL-001 T01–T09 and JEXL-002 T01 were confirmed passed by the project owner after local `mvn clean test` execution. JEXL-002 T02, T03, T04 and T05 were confirmed passed by the project owner. JEXL-002 T06, T07 and T08 were confirmed passed by the project owner. The owner confirmed `mvn clean test` passed against the complete T08 recovery-flowchart archive. The release version is `0.5.0`. ZIP integrity checks are separate from Maven test execution.

## JEXL-002-T03 — Expression complexity and nesting controls

Added pre-compilation lexical validation for expression nesting depth, token count and operator
count. The provisional defaults are 16 nested delimiters, 256 tokens and 64 operators per
expression. Quoted string contents are excluded from operator/delimiter counting. Unbalanced
delimiters and unterminated quoted strings are rejected before compilation. Added automated tests
for boundary behavior and renderer integration. This is not a parser/AST cost model and does not
provide hard CPU or memory containment; those limitations remain explicit for later tasks and the
execution-safety report.


## JEXL-002-T04 — Execution deadline, timeout and cancellation

Added a bounded expression executor and integrated it into template rendering. Each expression
is evaluated on a bounded daemon-worker pool with a zero-capacity queue and the configured execution
deadline. The initial T04 implementation used one worker; T06 makes the worker capacity configurable. Deadline expiry returns a controlled timeout exception and requests cancellation via
thread interruption. Cooperative cancellation is tested. If a task ignores interruption, the
worker remains occupied and subsequent work is rejected, preventing unbounded worker/queue
growth.

This is not hard in-process termination. Java cannot safely forcibly stop arbitrary computation;
a stuck task can continue consuming CPU/heap and occupy the worker until it exits. Guaranteed
containment and resource reclamation for hostile expressions require process isolation with OS
resource limits and a supervised kill/restart mechanism. T04 was confirmed passed by the project owner after local Maven verification.

## JEXL-002-T05 — Rendered Output-Size Limits

**Status:** Passed — project owner confirmed local `mvn clean test`.

- Enforced `maxRenderedOutputLength` across literal template text and evaluated expression results.
- Added `RenderedOutputLimitException` for controlled rejection when cumulative output would exceed the configured maximum.
- Added tests for exact-boundary acceptance, literal overflow, expression expansion overflow, and combined output overflow.
- Documented character-count semantics and the limitation that an intermediate expression result string may be allocated before its length is checked.
- Added `docs/EXECUTION-MODEL.md` with the T04 Mermaid execution flowchart, worker availability behavior, timeout/cancellation path, non-cooperative worker behavior, and process-isolation limitation.
- Updated the resource-control design and test plan.

T05 limits the final rendered output; it does not provide a hard heap ceiling. Process isolation remains necessary for hard CPU/memory containment of hostile workloads.


## JEXL-002-T06 — Concurrent execution and state isolation

**Status:** Passed — project owner confirmed local `mvn clean test`.

- Added `maxConcurrentEvaluations` to `ResourceControlConfig`, with a provisional default of four and validation that the value is positive.
- Updated `BoundedExpressionExecutor` to support a fixed maximum worker count while retaining a zero-capacity handoff queue and fail-closed rejection at capacity.
- Integrated the configured concurrency limit into `ExpressionTemplateRenderer`.
- Added concurrent render tests proving request-specific variables do not leak between concurrent contexts.
- Added defensive-snapshot tests proving subsequent caller mutations do not alter accepted nested maps/lists and exposed structures are unmodifiable.
- Added executor capacity tests proving configured workers can run concurrently and overflow submissions are rejected without queueing.
- Added `docs/EXPRESSION-LANGUAGE-GLOSSARY.md` defining expression-language, JEXL, expression, template, context, resource, timeout, cancellation, concurrency, isolation and related terms.
- Updated README, resource-control design, execution model and test plan.

The default concurrency value of four is provisional and requires workload measurement. Bounded worker count is not a hard CPU or memory ceiling. Non-cooperative timed-out tasks can continue occupying workers; if all workers are occupied, further work is rejected. Process isolation remains the required direction for hard containment of hostile workloads.


## JEXL-002-T07 — Resource exhaustion and recovery tests

**Status:** Passed — project owner confirmed local `mvn clean test`.

- Added `ResourceExhaustionRecoveryTest` covering worker reuse after evaluation exceptions, recovery after cooperative timeout, fail-closed behavior while non-cooperative work occupies capacity, recovery after that work exits, and repeated short evaluations.
- Used controlled latches rather than intentionally exhausting the JVM, creating unbounded threads, or triggering heap exhaustion.
- Documented that bounded worker admission and recovery tests do not establish hard CPU or memory ceilings.
- Updated the test plan with test identifiers, expected outcomes and process-isolation limitations.

The tests validate executor lifecycle and capacity recovery under controlled conditions. They do not prove containment of hostile expressions or guarantee that a non-cooperative computation can be forcibly terminated in-process.


## JEXL-002-T08 — Execution-safety report and final regression

**Status:** Passed — project owner confirmed local `mvn clean test` against the complete recovery-flowchart archive.

- Added `docs/EXECUTION-SAFETY-REPORT.md`, mapping each agreed acceptance criterion to implemented controls and available test evidence.
- Consolidated the resource-control defaults, their measurement semantics and known limitations.
- Recorded the distinction between caller deadline, cancellation request, actual task termination and resource reclamation.
- Explicitly documented that the current in-process executor does not guarantee hard CPU/heap limits or forced termination of non-cooperative computation.
- Documented process isolation with OS resource limits and supervisor-controlled termination as the direction for strong containment.
- Added a logging recommendation: SLF4J API with Log4j2 backend; Lombok `@Slf4j` as optional convenience. No logging dependencies or code were added in T08.
- Added a suggested T08 commit message.

JEXL-002 T01–T08 are complete and passed based on project-owner confirmation. The completed milestone is released as v0.5.0.


## 3. JEXL-002.1 — Logging foundation (T01–T06)

**Status:** Implementation delivered for project-owner verification.

- Added SLF4J 2.0.17 as the application logging API.
- Added Apache Log4j2 2.25.3 API, Core, and SLF4J 2 provider; Log4j2 is the sole configured SLF4J backend.
- Added Lombok 1.18.42 with Maven annotation-processor configuration.
- Added `src/main/resources/log4j2.xml` with console output and consistent timestamps, levels, thread names, logger names, and messages.
- Added safe operational logging to the bounded executor and template renderer, including admission rejection, timeout/cancellation requests, evaluation failure category, validation rejection, render completion duration, and output-limit rejection.
- Added logging foundation tests verifying the active SLF4J provider and runtime Log4j2 configuration.
- Added `docs/LOGGING.md` documenting levels, safe fields, prohibited data, and configuration.

The logging implementation deliberately excludes expression source, context values, rendered content, credentials, and exception messages from operational log events. Logging is diagnostic only and does not replace evaluation outcomes or error handling.

**Release:** `0.6.0` is the proposed version for JEXL-002.1, pending project-owner `mvn clean test` verification.


## 0.7.0 — JEXL-003: Expression Compilation, Validation and Reuse

- Added a separate expression validation and compilation API.
- Added safe syntax diagnostics with stable error codes and no source disclosure.
- Added a bounded, synchronized LRU cache for compiled expressions (default capacity 256; configurable; zero disables caching).
- Added cache metrics and explicit cache clearing.
- Integrated compiled-expression reuse into template rendering.
- Added tests for syntax validation, cache reuse, LRU eviction, disabled caching, complexity rejection, and concurrent compilation.
- Preserved existing sandbox restrictions, resource controls, execution isolation, recovery behavior, and logging safeguards.
- Removed obsolete `COMMIT-MESSAGE*.md` and `REPACKAGE-NOTES*.md` files as requested.

## 0.7.1 — JEXL-003 complexity-test correction

- Corrected the complexity-control regression test to exceed the configured default nesting limit (16) rather than using a four-level expression that is valid under the existing configuration.
- No production behavior, security policy, resource-control defaults, or expression semantics changed.
- Updated the project version and README version metadata.

## Version 0.8.0 — JEXL-004 (in progress)

- Evaluated JXLT capabilities for static/dynamic composition, conditional blocks, iteration and nested sections.
- Recorded the JXLT capability, security and resource-control assessment in `docs/JEXL-004-JXLT-ASSESSMENT.md`.
- Approved JXLT 3.7.1 backed by the existing restricted JEXL engine; Pebble remains a fallback only.
- Replaced the minimal interpolation harness with JXLT template rendering for static text and multiple `${...}` expressions.
- Added a bounded writer that enforces the configured rendered-output maximum during output production.
- Kept `$$` script directives disabled in T02 pending dedicated conditional and iteration controls.
- Preserved the existing bounded execution executor and isolated rendering context.

JEXL-004 T02 and T03 have been confirmed passed by the project owner. T04 is the current working increment; T05 remains open and T06 is conditional.


## 6. JEXL-004 — Template composition (v0.8.0 working increment)

### T01 — JXLT capability assessment and decision

- Evaluated JXLT expression interpolation and template directives for static/dynamic composition, conditions and iteration.
- Selected JXLT as the template composition mechanism, subject to explicit template validation and execution safeguards.
- Documented the assessment, security implications, supported scope, unsupported constructs and Pebble fallback criteria in `docs/JEXL-004-JXLT-ASSESSMENT.md`.
- Added official Apache JEXL API, project and release-note links to the README.

### T02 — Simple template composition

- Replaced the hand-written interpolation loop with JXLT template evaluation.
- Supports static text and multiple dynamic expressions in one template.
- Preserves a fresh isolated context per render and the existing bounded execution executor.
- Enforces expression length, lexical complexity and output limits.
- Rejects script directives in T02; directive support is deferred to T03/T04 with dedicated validation.
- Corrected regression issues found in the first T02 user test run: complexity validation is applied to embedded expressions before JXLT compilation; expression-length limits apply to each expression rather than the entire static template; and output-limit exceptions are unwrapped from JXLT's wrapper exception.

**Verification:** The project owner reported the first T02 `mvn clean test` run with 5 failures/errors. This correction archive has ZIP integrity checked only; Maven verification remains pending.


## JEXL-004-T02 — Simple template composition

**Status: PASSED — confirmed by project owner with `mvn clean test`.**

Implemented static text and multiple `${...}` / `#{...}` interpolations using JXLT, with expression validation, isolated rendering context, bounded execution and bounded output writing. The corrected regression-fix archive was accepted after the owner confirmed the complete Maven test suite passed. The archive suffix `0.8.1` identified a repackaging/regression-fix iteration; the Maven project version remains `0.8.0`.

## JEXL-004-T03 — Conditional sections (working increment)

Implemented the T03 conditional subset using JXLT directives: `$$if (condition)`, optional `$$else`, and `$$endif`. Nested conditional blocks are supported. Before JXLT compilation, the renderer validates directive pairing, duplicate/unmatched `else`, unmatched/missing `endif`, condition-expression length, and lexical complexity. Unsupported directives, including iteration directives reserved for T04, are rejected. Missing condition variables retain strict JEXL failure behavior; invalid condition syntax is rejected during template compilation with safe validation diagnostics. The existing restricted JEXL engine, fresh context per render, bounded executor/deadline, and bounded output writer remain in place.

**Verification:** ZIP integrity is checked by the packaging process. Maven tests have not been executed in this environment; T03 remains pending project-owner verification with `mvn clean test`.

### T03 file-change inventory

All paths are relative to the `jexl-demo/` project root.

**Modified**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/TEST-PLAN.md`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRendererTest.java`

**Added**
- None

**Deleted**
- None

## Release documentation SOP

Every release-notes update must list all files modified, added, and deleted in that increment. Lists must use project-root-relative paths; write `None` when a category is empty. The inventory must match the actual packaged change set.


## JEXL-004-T03 — Conditional directive compatibility correction

The initial T03 verification exposed a JXLT directive compatibility issue: the PoC-facing `$$endif` terminator was passed directly to JXLT, which interprets `$$end` as its closing directive. The renderer now validates the PoC directive structure first and normalizes each standalone `$$endif` line to JXLT's `$$end` syntax before compilation. Original line separators and static text are preserved.

The three reported errors are addressed by this normalization. This is a source-level correction only; Maven verification remains pending until the project owner reruns the full test suite.

### File-change inventory — T03 regression-fix package

**Modified**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `RELEASE-NOTES.md`

**Added**
- None

**Deleted**
- None


## JEXL-004-T03 — Conditional directive parser correction

The T03 conditional syntax is translated into native JEXL block statements before JXLT compilation. The accepted PoC forms remain `$$if (condition)`, `$$else`, and `$$endif`; they are translated respectively to `$$ if (condition) {`, `$$ } else {`, and `$$ }`. Native block syntax supports nested conditional sections and avoids treating `endif`/`end` as unresolved JEXL variables.

This correction is a packaging/regression-fix iteration. The Maven project version remains `0.8.0`. ZIP integrity is checked; Maven verification remains pending user execution.

### File change inventory — this correction

**Modified**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `RELEASE-NOTES.md`

**Added**
- None

**Deleted**
- None


## JEXL-004-T03 — Line-ending normalization defect correction

A deeper review of the repeated T03 failures identified an escaping defect in `normalizeConditionalDirectives`: the line-splitting and line-ending checks used regex/string literals that matched literal backslash sequences rather than actual newline characters. Consequently, a multi-line conditional template was processed as one line, corrupting the translated condition and causing JXLT compilation to fail. The renderer now splits on actual LF boundaries and preserves LF, CRLF, and CR line endings while translating each directive independently. A CRLF regression test was added.

**Verification:** ZIP integrity checked. Maven tests have not been executed in this environment; project-owner verification remains required.

### File-change inventory — this correction

**Modified**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRendererTest.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompilerTest.java`
- `RELEASE-NOTES.md`

**Added**
- None

**Deleted**
- None


## JEXL-004-T04 — Bounded list iteration (working increment)

Introduces the PoC iteration directives `$$for (var item : collectionExpression)` and `$$endfor`, translated to native JEXL block syntax after structural validation. Supports simple and nested list iteration, empty collections, and strict failure for missing collections. Each render receives an aggregate iteration budget (`maxTemplateIterations`, default 1,000) shared across nested lists. Existing per-collection entry limits, bounded execution deadline, sandbox restrictions, context isolation and bounded output writer remain in force.

**Verification:** ZIP integrity checked. Maven tests have not been executed in this environment; project-owner verification is pending.

### File-change inventory — JEXL-004-T04 package

**Modified**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/RESOURCE-CONTROL-DESIGN.md`
- `docs/TEST-PLAN.md`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfig.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `src/test/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfigTest.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRendererTest.java`

**Added**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/TemplateIterationLimitException.java`

**Deleted**
- None


### T04 regression correction — iteration declaration validation

The T04 validator now accepts the documented JXLT-style loop declaration `var item` by validating the declared identifier separately from the optional `var` keyword. The keyword remains part of the translated native JEXL loop statement. This corrects premature rejection of simple and nested loops and allows aggregate iteration-limit enforcement to execute. No resource limits or sandbox permissions were relaxed.

**Verification:** ZIP integrity checked. Maven test execution remains pending owner verification.

#### File-change inventory — T04 regression correction package

**Modified**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `RELEASE-NOTES.md`

**Added**
- None

**Deleted**
- None

### T04 regression correction — loop-variable visibility across interpolation

The previous correction allowed the `var item` declaration through validation but retained `var` in the translated JEXL script. JXLT evaluates interpolation expressions separately, so the script-local loop variable was not visible to `${item}` and loop bodies rendered empty. The renderer now removes the `var` declaration keyword during normalization, producing a loop-variable assignment in the shared render context while preserving the public template syntax `$$for (var item : collectionExpression)`. This allows interpolation to resolve the current item and allows the wrapped collection iterator to enforce the aggregate iteration budget. No sandbox permissions or resource limits were relaxed.

**Verification:** Source inspected and ZIP integrity checked. Maven tests have not been executed in this environment; project-owner verification is required.

#### File-change inventory — T04 loop-variable visibility correction package

**Modified**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `RELEASE-NOTES.md`

**Added**
- None

**Deleted**
- None

### T04 architectural correction — explicit template tree and scoped rendering contexts

The repeated loop-variable failures were caused by JXLT's separate evaluation scope for script directives and interpolation expressions. The renderer no longer delegates conditional/iteration execution to JXLT. It parses the supported template language into a small internal node tree (text, conditional, iteration) and evaluates each interpolation/condition through the existing restricted JEXL engine.

Each loop iteration receives a child variable map containing the current loop variable and inherited values. Nested loops therefore retain outer variables while shadowing only within their child scope. A single render-state counter is shared by all nested loops and enforces `maxTemplateIterations` before each loop body executes. The bounded executor, deadline, bounded output writer, restricted JEXL engine, expression complexity validation, and immutable `RenderingContext` boundary remain in use. No include/import, filesystem, network, or external template loading features are introduced.

This is a structural correction, not a claim of successful Maven verification. The project owner must run `mvn clean test` against this package.

**Verification:** ZIP integrity checked. Maven is unavailable in the package-preparation environment; test execution is pending project-owner verification.

#### File-change inventory — T04 scoped-rendering correction package

**Modified**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `RELEASE-NOTES.md`

**Added**
- None

**Deleted**
- None

## JEXL-004 T05 — Deterministic rendering (working increment)

Adds regression coverage for deterministic output across repeated renders, defensive context snapshots, non-mutation of caller-owned nested collections, unmodifiable context values, and independence of previously rendered content from later template revisions. `RenderingContext` already performs recursive defensive copying/freezing; this increment verifies and documents that contract. The renderer returns an immutable `String`; persisting that string as a delivery snapshot remains the caller's responsibility. No persistence layer or template-version repository is introduced by this PoC task.

T04 is recorded as passed based on the project owner's confirmation that the complete `mvn clean test` suite passed against the scoped-rendering package. T05 implementation is delivered for project-owner verification. Maven was not available in the package-preparation environment; no Maven test-pass claim is made for this increment.

### File-change inventory — JEXL-004 T05 package

All paths are relative to the `jexl-demo/` project root.

**Modified**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/TEST-PLAN.md`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRendererTest.java`

**Added**
- None

**Deleted**
- None

## JEXL-005-T02 — HTML output encoding (implementation increment)

Adds `ExpressionTemplateRenderer.renderHtml(...)` as an explicit HTML-output API while preserving the historical `render(...)` behavior. Dynamic values in HTML text nodes and quoted attributes are encoded. URL attributes receive URI syntax and scheme validation before attribute encoding. Dynamic interpolation in unquoted attributes, script/style content, comments, and unsupported markup positions is rejected. Tests cover HTML special characters, markup/script-like values, quoted attribute injection, URL encoding and rejected schemes, unsupported contexts, and backward compatibility.

Adds an incremental user manual and an output-safety report. The manual documents that `render(...)` is not HTML-safe and that HTML consumers must explicitly use `renderHtml(...)`.

**Security limitation:** The context recognizer is deliberately limited and is not a complete HTML5 parser. Static template source is trusted and not sanitized. URL scheme validation is not a host/destination allowlist. This increment is an experimental PoC, not production authorization.

**Verification:** Maven is unavailable in the package-preparation environment. Maven tests have not been executed here; project-owner verification with `mvn clean test` is required. ZIP integrity verification is separate.

### File-change inventory — JEXL-005-T02 package

All paths are relative to the `jexl-demo/` project root.

**Modified**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/TEST-PLAN.md`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`

**Added**
- `docs/OUTPUT-SAFETY-REPORT.md`
- `docs/USER-MANUAL.md`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/HtmlOutputEncoder.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/HtmlOutputEncodingTest.java`

**Deleted**
- None


## JEXL-005-T03 — Plain-text output handling (archive 0.8.12)

Added an explicit `renderPlainText(...)` API while preserving the legacy `render(...)` contract. Plain-text rendering preserves special characters, markup-looking content, LF/CRLF sequences and trailing newlines. Documentation clarifies that downstream callers must deliver the output as `text/plain`; plain-text rendering is not safe to embed as HTML. Added focused regression tests. Maven verification is pending project-owner execution.

### Complete file-change inventory — JEXL-005-T03

**Modified files**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/OUTPUT-SAFETY-REPORT.md`
- `docs/TEST-PLAN.md`
- `docs/USER-MANUAL.md`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`

**Added files**
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/PlainTextOutputHandlingTest.java`

**Deleted files**
- None

## JEXL-005-T03 — Plain-text output handling (archive 0.8.13 compilation correction)

Corrected Java string-literal escaping in the plain-text regression test. The test payload still includes embedded double quotes, single quotes, markup-like text and a special character; only the Java source representation was corrected. No production behavior changed.

**Verification:** ZIP integrity checked. Maven verification remains pending project-owner execution with `mvn clean test`.

### Complete file-change inventory — JEXL-005-T03 compilation correction

All paths are relative to the `jexl-demo/` project root.

**Modified files**
- `RELEASE-NOTES.md`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/PlainTextOutputHandlingTest.java`

**Added files**
- None

**Deleted files**
- None

## JEXL-002 — Resource-exhaustion recovery test stability correction (archive 0.8.14)

A local full-suite run reported an intermittent rejection in `repeatedShortEvaluationsDoNotExceedConfiguredCapacity`. The executor intentionally uses a zero-capacity `SynchronousQueue` and fail-closed rejection policy. A worker can briefly be unavailable while transitioning between completed tasks, so a sequential caller may observe a transient rejection even though the previous evaluation has completed. The test now retries transient capacity rejections within a bounded two-second deadline, consistent with the existing recovery-test approach. Production executor behavior and its zero-queue fail-closed policy are unchanged. This correction does not weaken the capacity bound or claim that every submission must be accepted immediately.

**Verification:** Source-level correction packaged; Maven tests have not been executed in this environment. Project-owner verification remains required with `mvn clean test`.

### Complete file-change inventory — archive 0.8.14

All paths are relative to the `jexl-demo/` project root.

**Modified files**
- `RELEASE-NOTES.md`
- `src/test/java/org/xplore/bluesky/poc/jexl/resource/ResourceExhaustionRecoveryTest.java`

**Added files**
- None

**Deleted files**
- None


## JEXL-005-T04 — Untrusted variable context coverage (archive 0.8.15)

Adds focused regression tests for untrusted values in HTML text nodes, quoted attributes, URL attributes, and selected conditional sections. The tests verify context-sensitive encoding, URL scheme validation, and that conditional branch selection does not bypass the existing HTML output-safety rules. No production rendering behavior, output format, or supported interpolation context is changed. Documentation is updated in the README, cumulative user manual, output-safety report, and test plan.

**Verification:** Maven is unavailable in the package-preparation environment. Maven tests have not been executed here; project-owner verification with `mvn clean test` is required. ZIP integrity verification is separate from Maven test verification.

### Complete file-change inventory — JEXL-005-T04

All paths are relative to the `jexl-demo/` project root.

**Modified files**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/OUTPUT-SAFETY-REPORT.md`
- `docs/TEST-PLAN.md`
- `docs/USER-MANUAL.md`

**Added files**
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/HtmlUntrustedInputContextTest.java`

**Deleted files**
- None


## JEXL-005-T05 — Output sanitization boundaries (archive 0.8.16)

Defines and tests the boundary between context-sensitive output encoding and HTML sanitization. The PoC does not implement a sanitizer or limited-HTML allowlist. Dynamic values in supported HTML contexts are encoded; unsupported dangerous interpolation contexts and unsafe URL schemes are rejected. Static template markup is preserved and must therefore be trusted and reviewed. Adds regression tests for this distinction and for failure without returning partial output. Updates the README, cumulative user manual, output-safety report, and test plan.

**Verification:** Maven is unavailable in the package-preparation environment. Maven tests have not been executed here; project-owner verification with `mvn clean test` is required. ZIP integrity verification is separate from Maven test verification.

### Complete file-change inventory — JEXL-005-T05

All paths are relative to the `jexl-demo/` project root.

**Modified files**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/OUTPUT-SAFETY-REPORT.md`
- `docs/TEST-PLAN.md`
- `docs/USER-MANUAL.md`

**Added files**
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/HtmlOutputEncoder.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/OutputSanitizationBoundaryTest.java`

**Deleted files**
- None


## JEXL-005-T05 — Output sanitization boundaries (archive 0.8.16)

**Owner verification:** PASSED — project owner confirmed `mvn clean test` on this archive.

The cumulative user manual was structurally corrected: subsections 5.4 and 5.5 now appear under Section 5, immediately after 5.3, before Section 6. No runtime behavior changed as part of this documentation correction. JEXL-005 T01–T05 is complete based on project-owner confirmations.

## JEXL-006 — Tenant-context isolation (archive 0.8.17)

Adds regression coverage for tenant-labelled context isolation when compiled expressions and a renderer are reused. Tests cover independent evaluation contexts over one cached expression, concurrent tenant-labelled rendering through one renderer using scalar context variables, and cache instance separation. The work does not introduce tenant authentication, authorization, tenant discovery, tenant-aware engine configuration, or tenant-specific cache partitioning. Expressions remain tenant-neutral; evaluation data is supplied separately per call. The report documents the host application's responsibility to authorize access and derive tenant scope from trusted context.

**Verification:** Maven was not available in the package-preparation environment. Maven tests have not been executed here; project-owner verification with `mvn clean test` is required. ZIP integrity verification is separate from Maven test verification.

### Complete file-change inventory — JEXL-006 (archive 0.8.17)

All paths are relative to the `jexl-demo/` project root.

**Modified files**
- `README.md`
- `RELEASE-NOTES.md`
- `docs/TEST-PLAN.md`
- `docs/USER-MANUAL.md`

**Added files**
- `docs/TENANT-CONTEXT-ISOLATION-REPORT.md`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/TenantContextIsolationTest.java`

**Deleted files**
- None


## JEXL-006 — Concurrent isolation test correction (archive 0.8.18)

The project-owner test run exposed that the concurrent-render test attempted to read `attributes.scope` from a nested Map. The deny-all JEXL sandbox intentionally does not allow Map property introspection, so strict evaluation correctly raised `JexlException.Property`. The test now uses a top-level scalar `scope` variable to validate concurrent tenant-labelled evaluation-context isolation without broadening sandbox permissions. Nested map/list defensive copying and immutability remain covered by the existing context snapshot tests; nested Map property access remains unsupported. No production code or security configuration is changed.

**Verification:** The project owner reported one error in the preceding archive. This correction is packaged for re-verification; Maven tests have not been executed in this environment.

### Complete file-change inventory — JEXL-006 correction (archive 0.8.18)

All paths are relative to the `jexl-demo/` project root.

**Modified files**
- `RELEASE-NOTES.md`
- `docs/TENANT-CONTEXT-ISOLATION-REPORT.md`
- `docs/TEST-PLAN.md`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/TenantContextIsolationTest.java`

**Added files**
- None

**Deleted files**
- None

# Release 0.8.19
**Release type:** Documentation-only
**Related task:** JEXL-006 — Concurrent Rendering and Tenant Context Isolation
## Changes
### Documentation
- Expanded the user manual with a Rendering Context section.
- Documented the `RenderingContext` constructors and supported input types.
- Documented defensive copying, immutability and configurable resource limits.
- Added tenant-context isolation guidance.
- Added Mermaid diagrams describing rendering-context lifecycle and concurrent rendering.
- Documented host-application responsibilities and security boundaries.
- Added tenant-context isolation implementation and regression-test documentation.
### Implementation
No production implementation changes are included in this documentation-only release.
### Testing
The JEXL-006 implementation baseline was previously verified with:
```javascript
mvn clean test
```
The tenant-context isolation regression coverage is documented in `TenantContextIsolationTest`.
## Compatibility
No runtime behaviour or public API changes are intended in this documentation-only release.
## Commit Message
```javascript
docs(jexl-006): document tenant-context isolation
```

# Documentation Release 0.8.19 — JEXL-007 Design Status and Documentation Reconciliation
**Release type:** Documentation update
**Maven project version:** 0.8.0
**Documentation release:** 0.8.19
**Summary**
- Reconciles the documented JEXL-006 baseline and the JEXL-007 design status.
- Separates the Maven POM version (`0.8.0`) from the documentation release number (`0.8.19`).
- Records approval of JEXL-007.2 Dependency Injection and Configuration Design v0.1.
- Records approval of JEXL-007.3 Concurrent Execution Test Design v1.0.
- Records approval of JEXL-007.4 Performance Benchmarking Strategy v0.2.
- Clarifies that design approval does not establish implementation, test execution, benchmark execution or final acceptance.
- Records the requirement to route all renderer expression compilation and validation through `ExpressionCompiler`.
- Preserves earlier task-level verification statements as historical records.
**Implementation status**
No new implementation capability is claimed by this documentation release. Spring Boot integration, compiler integration changes, concurrent integration test execution, performance benchmarking and final JEXL-007 acceptance remain pending verification.
**File inventory**
The exact modified, added and deleted file inventory must be completed against the actual release package. Do not infer or claim file changes from this release-note text alone.
- Modified files: To be confirmed against the packaged release.
- Added files: To be confirmed against the packaged release.
- Deleted files: None claimed.
# JEXL-007.4.3.4 — Metrics and Reporting
**Release type:** Benchmark harness and reporting update  
**Maven project version:** 0.8.0  
**Documentation release:** 0.8.20  
**Status:** Patch prepared; user-side Maven verification pending

## Changes
- Added common workload-report validation for schema version 1.1, exact `reportingWorkItem` identity (`JEXL-007.4.3.4`), workload presence, request-count reconciliation and measurement duration.
- Preserved `workItem` as the measured workload definition and added a separate `reportingWorkItem` field to prevent the reporting increment from being confused with the workload increment.
- Printed effective single-thread warm-up and measurement iteration counts to make command-line smoke-run overrides directly observable.
- Added `workload-summary.csv` with workload counts, successful throughput and latency distribution fields.
- Added `resource-samples.csv` with an explicitly labelled post-run JVM snapshot; it is not periodic or during-workload sampling.
- Added `report-validation.json` and links to the artifacts in each Markdown run summary.
- Added focused tests for report reconciliation and artifact generation.
- Kept the single-thread and concurrent workload definitions unchanged.
- Kept the full concurrent benchmark deferred; no failed attempt is promoted to accepted performance evidence.

## File inventory
**Modified**
- `src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationSingleThreadWorkload.java`
- `src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationConcurrentWorkload.java`
- `RELEASE-NOTES.md`

**Added**
- `src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationReportSupport.java`
- `src/test/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationReportSupportTest.java`
- `docs/JEXL-007.4.3.4-METRICS-AND-REPORTING.md`
- `README-JEXL-007.4.3.4.md`

**Deleted**
- None

## Verification
The report-support class compiled with Java 21 and its standalone report-generation smoke check passed against representative single-thread and concurrent report structures. Maven was unavailable in the preparation environment, so the Maven test/build and Spring-integrated harness execution have not been independently verified. User-side verification is required before accepting this increment.

## Compatibility
No POM, production renderer, compiler, executor or resource-control configuration changes are included. Existing JSON reports remain historical schema 1.0 evidence; new runs generated by the updated harness use schema 1.1.

# JEXL-007.5 — Resource and Scalability Validation (implementation step 1)
**Release type:** Resource-validation tests and finite-load evidence harness  
**Maven project version:** 0.8.0  
**Status:** Source changes prepared; user-side Java 21/Maven verification pending

## Changes
- Added Spring-managed renderer pressure tests for invalid external resource-property binding, capacity saturation/rejection, timeout/cancellation, recovery, and cooperative in-flight shutdown.
- Added exact-at-limit tests for individual expression nesting/token/operator dimensions, expression-length pre-compilation rejection, and aggregate nested template iteration.
- Added a finite repeated-load harness separate from JEXL-007.4.3, with bounded worker/operation settings, operation accounting, periodic heap/CPU/thread sampling, run metadata, and source-tree SHA-256.
- Kept production source, POM, resource-control defaults, executor behavior, and sandbox policy unchanged.

## File inventory
**Modified**
- `src/test/java/org/xplore/bluesky/poc/jexl/resource/ExpressionComplexityValidatorTest.java`
- `src/test/java/org/xplore/bluesky/poc/jexl/resource/ResourceInputLimitsTest.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRendererTest.java`
- `src/test/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompilerTest.java`
- `RELEASE-NOTES.md`
- `docs/JEXL-007.5-SOURCE-TO-ACCEPTANCE-COVERAGE-MATRIX.md`

**Added**
- `src/test/java/org/xplore/bluesky/poc/jexl/spring/JexlSpringResourcePressureTest.java`
- `src/test/java/org/xplore/bluesky/poc/jexl/validation/ResourceScalabilityHarnessTest.java`
- `docs/JEXL-007.5-IMPLEMENTATION-STEP-1.md`
- `README-JEXL-007.5-STEP-1.md`

**Deleted**
- None

## Verification
The source changes were reviewed against the uploaded JEXL-Demo baseline. Maven is not installed in the preparation environment; no compilation, test execution, finite-load run, or build success is claimed. User-side focused tests, harness execution, full regression suite, and evidence review are required before acceptance.

## Limitations
The finite-load harness is a bounded functional/resource observation, not a performance benchmark or capacity certification. JVM observations do not establish hard CPU/heap containment. JEXL-007.4.3.3 remains deferred and unchanged.


# JEXL-007.5 — Bounded Completion Pass
**Release type:** Test-only Spring integration correction and acceptance-status reconciliation  
**Maven project version:** 0.8.0 (unchanged)  
**Status:** Bounded completion pass verified; JEXL-007.5 remains partially accepted

## Changes
- Corrected the Spring pressure test to inject its test-only compiler explicitly into the Spring-managed renderer.
- Reconciled RV-01 through RV-08 evidence status; RV-06 remains partially accepted with telemetry gaps explicitly deferred.
- Added verification commands and exact file inventory.

## File inventory
**Modified:** `src/test/java/org/xplore/bluesky/poc/jexl/spring/JexlSpringResourcePressureTest.java`; `docs/JEXL-007.5-RESOURCE-AND-SCALABILITY-VALIDATION.md`; `docs/JEXL-007.5-SOURCE-TO-ACCEPTANCE-COVERAGE-MATRIX.md`; `README-JEXL-007.5.md`; `RELEASE-NOTES.md`.

**Added:** `docs/JEXL-007.5-BOUNDED-COMPLETION-RELEASE-NOTES.md`.

## Owner verification (2026-12-03)
- Isolated CT17 passed, including five repeated invocations.
- Full `mvn -Pbenchmarks test`: BUILD SUCCESS; 174 tests, 0 failures, 0 errors, 0 skipped; 11.325 seconds.
- RV-06 remains partially accepted because non-heap, GC, compiler-cache and executor telemetry are absent from the supplied reports. RV-02 exact-boundary caveats remain documented.

No production source, POM, resource defaults, sandbox policy or executor behaviour changed. JEXL-007.4.3.3 remains deferred.


# JEXL-007.4.3.3 — Executor hand-off and concurrent report correction (2026-12-08)

**Status:** Source correction prepared; owner-side Maven verification pending.

- Replaced `SynchronousQueue`-only submission with semaphore admission and a bounded internal hand-off buffer. The semaphore keeps active plus queued operations at or below `maxConcurrentEvaluations`; genuine saturation remains fail-closed.
- Permit release is tied to actual callable completion, not merely caller timeout/future cancellation. Non-cooperative work retains its permit until it exits.
- Added repeated sequential submission coverage at capacities 1, 2, 4 and 8 while retaining overflow rejection and timeout/recovery tests.
- Corrected concurrent workload phase accounting: preload, warm-up and measurement are separate; failed preload/warm-up skips measurement; request failures carry phase/workload/worker/iteration; aggregate counts and report invariants are validated.
- Updated current execution/resource-control documentation and recorded historical evidence limitations.

**Verification:** A standalone Java check passed 20,000 sequential submissions at each capacity 1, 2, 4 and 8, and confirmed capacity-2 overflow rejection. Maven is unavailable in the preparation environment; focused Maven tests, full regression suite, JMH-profile compilation and the standard benchmark remain pending owner execution. JEXL-007.4.3.3 remains **open / not accepted**.
