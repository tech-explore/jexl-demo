# Standalone JEXL Expression Demo

**Version:** 0.8.0  
**Status:** Experimental — non-production  
**Purpose:** A domain-neutral console demonstration of Apache Commons JEXL 3.7.1, with a deny-by-default security configuration retained from the isolated PoC.

This project is independent of the Clinical MVP Platform and Notification module. It has no Spring Boot, database, network, filesystem, or platform-service integration.

## Requirements

- Java 21
- Maven 3.9+
- Internet access on the first Maven run to resolve dependencies

## Logging

The application uses SLF4J as its logging API, Apache Log4j2 as its sole logging backend, and Lombok `@Slf4j` for logger-field generation. The default configuration is `src/main/resources/log4j2.xml` and writes operational logs to the console. The application logs lifecycle and resource-control outcomes without logging expression source, rendering-context values, or rendered output. See `docs/LOGGING.md` for conventions and safety rules.

## Run the demo

Run the included expression examples:

```bash
mvn clean test
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```

Start the interactive expression prompt:

```bash
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```

The interactive prompt exposes only a fixed set of simple values:

| Variable | Example value |
| --- | --- |
| `amount` | `125.5` |
| `quantity` | `4` |
| `limit` | `400` |
| `status` | `ACTIVE` |
| `enabled` | `true` |
| `attempts` | `2` |

Try expressions such as:

```text
amount * quantity
amount * quantity <= limit
status == 'ACTIVE' && enabled
attempts < 5 ? 'CONTINUE' : 'STOP'
```

Enter `:q` to exit.

## Included examples

The default run demonstrates arithmetic, comparisons, conditional expressions, boolean logic, string equality and numeric calculations. It then runs security probes such as class introspection and method invocation. The expected behavior is that ordinary expressions evaluate and prohibited introspection/method calls are rejected by the configured profile.

## Project structure

- `RestrictedJexlEngine` — central engine configuration.
- `RenderingContext` — immutable input boundary that rejects arbitrary Java object types.
- `ExpressionTemplateRenderer` — controlled template-tree rendering for static text, `${expression}` interpolation, validated conditional sections and bounded list iteration, using the restricted JEXL engine with bounded execution and output.
- `JexlExpressionDemo` — standalone console demonstration.
- `src/test` — automated functional and security regression tests.
- `docs` — security threat model and PoC test plan.

## Security and limitations

The engine combines `JexlPermissions.NONE` with `JexlSandbox(false)`. This is a deny-by-default starting profile, not proof of a complete sandbox. Do not treat the demo as safe for hostile expressions or multi-tenant production use merely because a small test suite passes.

The PoC must still validate JEXL 3.7.1 behavior across reflection, property/method access, coercion, collection operations, resource exhaustion, and concurrency. In-process restrictions are not equivalent to operating-system isolation. If untrusted user-authored expressions are a requirement and robust resource containment cannot be demonstrated, evaluate process isolation.

No production adoption is authorized by this demo. It does not change the status or decisions of NOTIF-ADR-005.


## Expanded validation suite (v0.3.0)

The JUnit suite now covers arithmetic, comparisons, conditionals, boolean logic, multi-part string composition, regular-expression matching, and combined string/business-rule expressions. Security regression probes check class introspection on multiple scalar types and attempted String/collection method invocation. The `RenderingContext` tests also verify rejection of arbitrary application objects and immutability of nested scalar collections.

The sandbox is expected to deny some operations by returning `null`; tests therefore assert the observed denial result rather than assuming every denial throws an exception. A `null` result is evidence for that specific probe only, not proof that the expression engine is a complete sandbox.

Run the complete suite with `mvn clean test`. The project maintainers must review any changed JEXL version, sandbox configuration, or allowlist against these regression tests.


## JEXL-001-T01 — Sandbox configuration review

The current engine configuration has been reviewed and documented in
`docs/SECURITY-CONFIGURATION-REVIEW.md`.
The review records the roles of `JexlPermissions.NONE`, `JexlSandbox(false)`,
strict mode, silent mode, and the existing context boundary. It also records
observed denial results and explicitly lists the remaining adversarial tests.
This task completion is not a complete sandbox certification.

## JEXL-001 — Security validation baseline

**Status:** T01–T09 passed based on the project owner's successful `mvn clean test` confirmations.

The suite includes focused probes for reflection, class resolution/construction, static access,
namespace access, object/property access, collection access, and evaluation-context exposure.
`SecurityRegressionBaselineTest` adds a compact regression gate while retaining the detailed
T02–T08 test classes.

The work is validation-only: the engine retains `JexlPermissions.NONE` and `JexlSandbox(false)`.
No broad map/list accessor permissions, application namespaces, dependencies, or platform
integrations were introduced. `RenderingContext` rejects unsupported Java object types and
validates accepted values. Nested maps/lists can be supplied as data, but their member access is
denied by the current sandbox profile.

See:

- `docs/TEST-PLAN.md` — consolidated test plan, task status, evidence and deferred gates.
- `RELEASE-NOTES.md` — consolidated release notes (v0.6.0) and JEXL-001/JEXL-002 task history.
- `docs/SECURITY-CONFIGURATION-REVIEW.md` — configuration review.

A passing finite regression suite is not complete sandbox certification and does not authorize
production adoption. Resource limits, safe termination/isolation, tenant/concurrency isolation,
function allowlisting, output safety, integration, performance, and dependency/license review
remain open for later milestones. Completion of JEXL-001 closes only its T01–T09 task list.

## Next milestone

**JEXL-003 — Function and Template Capability Evaluation** is the next candidate milestone. Scope and acceptance criteria should be approved separately before implementation.


## JEXL-002-T01 — Resource-control configuration

The JEXL-002 resource-control configuration contract is defined in
`ResourceControlConfig`. Its provisional defaults and enforcement ownership are
documented in `docs/RESOURCE-CONTROL-DESIGN.md`.
This increment validates configuration values only; it does not yet enforce
expression, context, output, or execution limits. The 250 ms execution deadline
is a target for later validation, not a hard in-process termination guarantee.
See `RELEASE-NOTES.md` for the consolidated release history.


### JEXL-002-T02 — Input limits

The renderer rejects expression source exceeding `maxExpressionLength` before compilation. `RenderingContext` enforces the configured top-level variable count, individual string/key length, recursive map/list nesting depth, and per-collection entry count. The defaults come from `ResourceControlConfig.DEFAULT`; explicit configuration can be supplied through constructor overloads. These checks bound accepted inputs but do not provide execution-time, CPU, heap, or output-size containment.

### JEXL-002-T03 — Expression complexity controls

Expressions are lexically checked before JEXL compilation for maximum delimiter nesting,
token count and operator count. The provisional defaults are 16 nesting levels, 256 tokens
and 64 operators per expression. This is an input-complexity guard, not an AST cost model or
hard CPU/memory limit. See `docs/RESOURCE-CONTROL-DESIGN.md` for semantics and limitations.


### JEXL-002-T04 — Execution deadline and cancellation

Each expression evaluation is submitted to a bounded executor with a configurable worker limit (`maxConcurrentEvaluations`, provisional default four) and awaited using `ResourceControlConfig.executionTimeout`. A deadline expiry returns
`ExpressionExecutionTimeoutException` and requests cancellation with thread interruption.
If a previous task remains active and ignores interruption, new work is rejected rather than
creating additional evaluation threads or an unbounded queue. The worker is daemonized so a
stuck evaluation cannot keep the JVM alive during shutdown.

This is best-effort in-process cancellation, not a hard CPU/memory boundary. Java interruption
cannot forcibly terminate arbitrary computation. A stuck task can occupy a worker until
it exits; when all configured workers are occupied, new work is rejected. Reliable containment of hostile or non-cooperative expressions requires a separate
process boundary. See `docs/RESOURCE-CONTROL-DESIGN.md`.

## Execution model and output limits

The bounded in-process execution model, including its Mermaid flowchart and timeout/cancellation limitations, is documented in `docs/EXECUTION-MODEL.md`. Rendered output is bounded by `maxRenderedOutputLength`; see `docs/RESOURCE-CONTROL-DESIGN.md` for enforcement semantics and limitations.


## Expression-language terminology

The project glossary at `docs/EXPRESSION-LANGUAGE-GLOSSARY.md` defines expression, template, context, resource, resource limit, evaluation, timeout, cancellation, concurrency, state isolation, sandbox and related terms used throughout the demo.

## JEXL-002-T06 — Concurrent execution and state isolation

The renderer uses a configurable bounded number of evaluation workers (provisional default: four). A semaphore limits admitted in-flight operations to that capacity; a bounded internal hand-off buffer absorbs worker lifecycle timing but cannot increase admission capacity. Each render creates its own JEXL context, while the validated `RenderingContext` is an immutable defensive snapshot. Work submitted while all admission permits are held is rejected. This bounds concurrent in-process evaluations; it does not impose hard per-task CPU or heap limits.


## JEXL-002-T07 — Resource exhaustion and recovery

Added controlled executor recovery tests for evaluation failures, cooperative timeout, non-cooperative
work occupying worker capacity, capacity recovery after task exit, and repeated short evaluations.
The tests avoid destabilizing the JVM through deliberate heap/thread exhaustion. They do not provide
hard CPU or memory isolation; process isolation with operating-system limits remains necessary for
reliable containment of hostile workloads. See `docs/TEST-PLAN.md` and `docs/RESOURCE-CONTROL-DESIGN.md`.


## JEXL-002-T08 — Execution-safety report and final regression

The consolidated execution-safety assessment is available in `docs/EXECUTION-SAFETY-REPORT.md`. It maps the agreed acceptance criteria to implemented controls and test evidence, records provisional defaults and their measurement semantics, and explicitly distinguishes caller timeout from actual task termination and resource reclamation.

The report concludes that the current bounded in-process executor is a best-effort control, not a hard CPU or heap sandbox. Strong containment of hostile or non-cooperative expressions requires a supervised process/container boundary with operating-system resource limits.

JEXL-002 T01–T08 are closed based on project-owner confirmation that `mvn clean test` passed against the T08 recovery-flowchart archive. The completed JEXL-002 baseline is 0.5.0; JEXL-002.1 logging foundation is proposed as 0.6.0 pending local verification.


## Expression compilation and reuse (JEXL-003)

`ExpressionCompiler` separates validation/compilation from evaluation. `validate(source)` performs the existing lexical/resource checks and JEXL syntax parsing without evaluating. `compile(source)` returns a reusable compiled expression. A synchronized access-ordered LRU cache bounds retained compiled expressions (default capacity: 256); pass a different capacity to tune it, or `0` to disable caching. Cache metrics expose size, capacity, compilation count, and cache hits. Cache operations are serialized to prevent duplicate concurrent compilation for the same expression.

Syntax failures use `ExpressionValidationException` with a stable error code and a source-free message. Do not expose parser internals or expression source in external error responses. Compilation and cache reuse do not bypass the existing sandbox, input limits, or bounded evaluation executor.

## JEXL-004 — JXLT template composition

The JEXL-004 capability assessment evaluated `JxltEngine.Template`, but the accepted T04 implementation uses a controlled template-tree renderer because JXLT script and interpolation scopes did not reliably expose loop variables. The renderer evaluates expressions through the existing restricted `JexlEngine`. It supports static text, `${...}` / `#{...}` interpolation, validated conditional sections, and bounded list iteration. The PoC directive subset is deliberately limited to `$$if`, `$$else`, `$$endif`, `$$for (var item : collection)`, and `$$endfor`; other script directives and external includes remain unsupported.

The capability assessment, security implications, resource-control requirements, unsupported constructs and approved JXLT decision are documented in `docs/archive/development-patches/JEXL-004/JEXL-004-JXLT-ASSESSMENT.md`.

Official references:

- [Apache Commons JEXL 3.7.1 API and JXLT overview](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/package-summary.html)
- [JxltEngine.Template API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/JxltEngine.Template.html)
- [JxltEngine API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/JxltEngine.html)
- [JEXL 3.7.1 release notes](https://commons.apache.org/proper/commons-jexl/changes.html)
- [JexlPermissions API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/introspection/JexlPermissions.html)


## JXLT reference documentation

JEXL-004 began with an evaluation of Apache Commons JEXL Template Language (JXLT). The accepted renderer now uses a controlled template tree and the restricted JEXL engine for predictable directive scoping. The capability assessment, security decision, limitations and implementation safeguards are documented in `docs/archive/development-patches/JEXL-004/JEXL-004-JXLT-ASSESSMENT.md`.

- [Apache Commons JEXL 3.7.1 API documentation](https://commons.apache.org/proper/commons-jexl/apidocs/)
- [Apache Commons JEXL changes and release notes](https://commons.apache.org/proper/commons-jexl/changes.html)
- [Apache Commons JEXL project documentation](https://commons.apache.org/proper/commons-jexl/)


## Template composition (JEXL-004)

The rendering PoC supports static text, `${...}` / `#{...}` interpolation, conditional sections using `$$if (condition)`, `$$else`, and `$$endif`, and list iteration using `$$for (var item : collection)` / `$$endfor`. Nested conditions and nested list iteration are supported. The renderer parses the supported directive subset into a controlled internal template tree and evaluates expressions through the restricted JEXL engine. Each render uses an immutable defensive `RenderingContext` snapshot and enforces the aggregate `maxTemplateIterations` budget (default 1,000), per-collection `maxCollectionEntries`, bounded execution deadline and rendered-output limit. Repeated rendering with identical inputs is deterministic. Rendered output is returned as an immutable `String`; callers can persist that value as the accepted delivery-content snapshot so later template changes do not alter it. Empty collections render no loop body; missing collections fail under strict JEXL behavior. Unsupported directives and external includes remain rejected.

Example:

```text
$$if (enabled)
Hello ${recipientName}, your request is ready.
$$else
Your request is not currently enabled.
$$endif
```

See `docs/archive/development-patches/JEXL-004/JEXL-004-JXLT-ASSESSMENT.md` and `docs/TEST-PLAN.md`.

## Release documentation SOP

Every change to `RELEASE-NOTES.md` must include a file-change inventory for the complete increment, with separate **Modified**, **Added**, and **Deleted** lists. Use project-root-relative paths. Explicitly write `None` for an empty category. Keep this inventory synchronized with the actual packaged change set.

## HTML output rendering (JEXL-005-T02)

`ExpressionTemplateRenderer.render(...)` retains the original plain-text rendering behavior and is **not** an HTML-safe API. For HTML output, use `ExpressionTemplateRenderer.renderHtml(...)`, which encodes dynamic values in supported HTML text and quoted-attribute contexts and validates URL attribute values before attribute encoding. Dynamic interpolation in unquoted attributes, script/style content, comments, and unsupported markup positions is rejected. Static HTML template source remains trusted input and is not sanitized by the renderer.

See `docs/OUTPUT-SAFETY-REPORT.md` for the security boundaries and limitations, and `docs/USER-MANUAL.md` for usage instructions. The HTML context recognizer is intentionally limited and must not be considered a complete HTML5 parser or a production security boundary.


## Plain-text output handling (JEXL-005-T03)

Use `renderPlainText(template, context)` for explicit plain-text output. It preserves special characters, markup-looking values, and LF/CRLF newline sequences; it does not HTML-escape content. The caller is responsible for delivering/displaying the result as `text/plain` (for example, `Content-Type: text/plain; charset=UTF-8`). Do not place plain-text output into an HTML document as though it were safe HTML; use `renderHtml(...)` for supported HTML output.

## Untrusted HTML input coverage (JEXL-005-T04)

The T04 regression suite exercises untrusted values in HTML text nodes, quoted attributes, URL attributes, and selected conditional sections. Text and attribute values are encoded according to their detected context; URL values additionally pass the existing URI/scheme checks. Conditional selection does not bypass output encoding. This test coverage does not expand the supported HTML contexts or remove the documented limitations of the lexical context recognizer.


## HTML output safety boundary

Use `renderHtml(...)` for supported HTML output contexts and `renderPlainText(...)` for plain text. HTML output encoding is not HTML sanitization: dynamic values are encoded or rejected by context, while static template markup is preserved and must come from a trusted, reviewed source. No limited-HTML sanitizer or allowlist is included. See `docs/OUTPUT-SAFETY-REPORT.md` for the supported contexts, deferred sanitizer capability, and production limitations.


## Tenant-context isolation (JEXL-006)

The PoC validates that immutable rendering-context snapshots, request-local render state, and context-neutral cached expressions do not leak values across tenant-labelled requests, including concurrent use of a shared renderer. These tests do not implement tenant authentication or authorization. See `docs/TENANT-CONTEXT-ISOLATION-REPORT.md`.


# JEXL-007.4.3.1 — Harness Foundation Patch

This patch implements only the foundation increment:

- Start the actual `JexlSpringConfiguration` application context.
- Resolve the configured properties, resource configuration, engine, compiler, and renderer.
- Verify singleton bean identity.
- Execute one plain-text smoke render and verify that the shared compiler was exercised.
- Close the context through Spring so the renderer's configured `close` destruction method runs.
- Observe remaining `jexl-evaluation-*` threads for up to two seconds after shutdown.
- Write a unique JSON lifecycle/readiness report under `benchmark-results/integration-load/runs/<run-id>/`.

No load generation, concurrency workload, CSV output, production configuration change, or performance threshold is included in this increment.

## Files

- `src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationHarnessFoundation.java`
- `src/test/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationHarnessFoundationTest.java`
- `docs/archive/development-patches/JEXL-007/JEXL-007.4.3-INTEGRATION-LOAD-HARNESS-SPECIFICATION.md`

The implementation expects the already-approved `JexlSpringConfiguration` and `JexlResourceProperties` classes in the project at:

- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlSpringConfiguration.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlResourceProperties.java`

It also expects the current `ExpressionCompiler`, `ExpressionTemplateRenderer`, `RenderingContext`, and `ResourceControlConfig` APIs supplied for this work.

## Apply

Copy the `src/` and `docs/` directories into the existing project root, preserving paths. Do not replace the project POM; the supplied POM already contains the `benchmarks` source profile and `exec-maven-plugin`.

## Verify and run

```bash
mvn test
mvn -Pbenchmarks package
mvn -Pbenchmarks exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationHarnessFoundation -Dexec.classpathScope=runtime
```

Do not run `mvn clean` for this increment. Existing benchmark outputs must be preserved.

The runner writes one new `run-metadata.json` report per execution. Existing run directories are never reused. The smoke-render duration is a readiness observation, not a performance benchmark.

# JEXL-007.4.3.2 — Single-thread Workload Patch

This patch adds the first sequential integration workload to the existing JEXL-007.4.3 harness. It uses the actual Spring-managed renderer and does not change production code or the Maven POM.

## Included

- Six deterministic workloads: static text, warm interpolation, cold-cache interpolation, conditional rendering, iteration, and HTML interpolation.
- One caller thread; no concurrent submission or saturation test.
- Configurable warm-up and measurement iteration counts.
- Fresh `RenderingContext` for every request.
- Request latency measured around the renderer invocation only.
- Successful throughput measured against the complete measured-loop duration.
- Per-workload compilation/cache counters and cache size.
- Unique JSON and Markdown reports under `benchmark-results/integration-load/runs/<run-id>/`.
- Spring context shutdown and renderer worker-thread observation.

## Files

- `src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationSingleThreadWorkload.java`
- `src/test/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationSingleThreadWorkloadTest.java`
- `docs/archive/development-patches/JEXL-007/JEXL-007.4.3.2-SINGLE-THREAD-WORKLOAD-DESIGN.md`

The existing JEXL-007.4.3.1 foundation source and approved parent specification are not replaced by this patch. The new design is included as an incremental child-task document.

## Apply

Copy the `src/` and `docs/` directories into the existing project root, preserving paths. Do not replace `pom.xml`; the existing `benchmarks` profile already compiles `src/jmh/java` and the existing `exec-maven-plugin` is sufficient.

## Verify and execute

```bash
mvn -Pbenchmarks test
mvn -Pbenchmarks package
mvn -Pbenchmarks exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationSingleThreadWorkload -Dexec.classpathScope=runtime
```

Optional quick functional run:

```bash
mvn -Pbenchmarks exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationSingleThreadWorkload -Dexec.classpathScope=runtime -Djexl.integration.warmupIterations=10 -Djexl.integration.measurementIterations=100
```

Defaults are 1,000 warm-up and 10,000 measured iterations per workload. The optional properties are `jexl.integration.warmupIterations` and `jexl.integration.measurementIterations`.

Do not run `mvn clean`. Do not interpret the quick-run parameters as comparable performance evidence. No numerical performance threshold is applied in this increment.

## Verification limitation

Maven and project dependency jars are not installed in the authoring environment. The patch has not been compiled or tested here. Run the verification commands in the repository and share the output and generated `workload-results.json` for review before closing JEXL-007.4.3.2.

# JEXL-007.4.3.3 — Concurrent Workload Patch

## Patch contents

Copy the following files into the root of `C:\jexl-demo`, preserving the directory structure:

| Action | Project-relative path |
| --- | --- |
| Add | `src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationConcurrentWorkload.java` |
| Add | `src/test/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationConcurrentWorkloadTest.java` |
| Add | `docs/archive/development-patches/JEXL-007/JEXL-007.4.3.3-CONCURRENT-WORKLOAD-DESIGN.md` |

No existing files are replaced. No POM changes are required.

## Build and test

Run from `C:\jexl-demo`:

```powershell
mvn -Pbenchmarks test
mvn -Pbenchmarks package
```

Do not run `mvn clean` for benchmark reruns.

## Quick verification run

```powershell
mvn -Pbenchmarks exec:java `
  -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationConcurrentWorkload `
  -Dexec.classpathScope=runtime `
  -Djexl.integration.concurrencyLevels=1,2,4,8 `
  -Djexl.integration.warmupIterations=2 `
  -Djexl.integration.measurementIterations=5
```

## Standard run

```powershell
mvn -Pbenchmarks exec:java `
  -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationConcurrentWorkload `
  -Dexec.classpathScope=runtime
```

Defaults: concurrency levels `1,2,4,8`; 100 warm-up and 1,000 measured iterations per worker/workload; 30-second start timeout; 120-second completion timeout.

## Optional overrides

- `jexl.integration.concurrencyLevels` — comma-separated positive, unique integers.
- `jexl.integration.warmupIterations` — non-negative integer.
- `jexl.integration.measurementIterations` — positive integer.
- `jexl.integration.startTimeoutSeconds` — positive integer.
- `jexl.integration.completionTimeoutSeconds` — positive integer.

## Capacity alignment note

The existing renderer has bounded semaphore admission and a bounded internal hand-off buffer. For each concurrency level, the harness creates a fresh Spring context and overrides only the benchmark's primary `ResourceControlConfig.maxConcurrentEvaluations` to equal the caller concurrency. All other property-derived resource settings are retained. The original property-derived capacity is included in the report. This avoids turning the eight-caller run into an unintended rejection/saturation test; it does not modify production configuration.

## Output

Each run creates a unique directory under:

```text
benchmark-results/integration-load/runs/<run-id>/
```

It contains `workload-results.json` and `summary.md`. Preserve existing run directories and JMH JSON files.

## Acceptance review

A successful run must report `SUCCESS`, six workload results for each requested concurrency level, zero failed measured operations, expected output verification, latency samples and statistics, throughput, compiler/cache counters, and zero remaining benchmark caller or renderer worker threads. No performance threshold is applied.

## Release-history entry

Append the following entry at the end of the project's existing `RELEASE-NOTES.md` after the patch has been applied and verified:

```markdown
### JEXL-007.4.3.3 — Concurrent Workload
- Added `src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationConcurrentWorkload.java` for coordinated concurrent rendering at configurable caller concurrency levels.
- Added `src/test/java/org/xplore/bluesky/poc/jexl/benchmark/integration/IntegrationConcurrentWorkloadTest.java` for multi-level workload/report verification.
- Added `docs/archive/development-patches/JEXL-007/JEXL-007.4.3.3-CONCURRENT-WORKLOAD-DESIGN.md` documenting scope, capacity alignment, measurements and acceptance criteria.
- No existing files modified or deleted; no POM changes.
```



### JEXL-007.4.3.3 executor/reporting correction (2026-12-08)

The executor now uses semaphore admission plus a bounded internal hand-off buffer, preventing transient post-completion worker hand-off rejection without admitting work beyond configured capacity. The concurrent workload report separates preload, warm-up and measurement outcomes and validates count consistency. See [`docs/archive/development-patches/JEXL-007/JEXL-007.4.3.3-EXECUTOR-AND-REPORTING-CORRECTIONS.md`](docs/archive/development-patches/JEXL-007/JEXL-007.4.3.3-EXECUTOR-AND-REPORTING-CORRECTIONS.md). Maven verification and the standard benchmark rerun remain pending.
