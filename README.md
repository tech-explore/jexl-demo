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
|---|---:|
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
[`docs/SECURITY-CONFIGURATION-REVIEW.md`](docs/SECURITY-CONFIGURATION-REVIEW.md).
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

- [`docs/TEST-PLAN.md`](docs/TEST-PLAN.md) — consolidated test plan, task status, evidence and deferred gates.
- [`RELEASE-NOTES.md`](RELEASE-NOTES.md) — consolidated release notes (v0.6.0) and JEXL-001/JEXL-002 task history.
- [`docs/SECURITY-CONFIGURATION-REVIEW.md`](docs/SECURITY-CONFIGURATION-REVIEW.md) — configuration review.

A passing finite regression suite is not complete sandbox certification and does not authorize
production adoption. Resource limits, safe termination/isolation, tenant/concurrency isolation,
function allowlisting, output safety, integration, performance, and dependency/license review
remain open for later milestones. Completion of JEXL-001 closes only its T01–T09 task list.

## Next milestone

**JEXL-003 — Function and Template Capability Evaluation** is the next candidate milestone. Scope and acceptance criteria should be approved separately before implementation.


## JEXL-002-T01 — Resource-control configuration

The JEXL-002 resource-control configuration contract is defined in
`ResourceControlConfig`. Its provisional defaults and enforcement ownership are
documented in [`docs/RESOURCE-CONTROL-DESIGN.md`](docs/RESOURCE-CONTROL-DESIGN.md).
This increment validates configuration values only; it does not yet enforce
expression, context, output, or execution limits. The 250 ms execution deadline
is a target for later validation, not a hard in-process termination guarantee.
See [`RELEASE-NOTES.md`](RELEASE-NOTES.md) for the consolidated release history.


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

The bounded in-process execution model, including its Mermaid flowchart and timeout/cancellation limitations, is documented in [`docs/EXECUTION-MODEL.md`](docs/EXECUTION-MODEL.md). Rendered output is bounded by `maxRenderedOutputLength`; see [`docs/RESOURCE-CONTROL-DESIGN.md`](docs/RESOURCE-CONTROL-DESIGN.md) for enforcement semantics and limitations.


## Expression-language terminology

The project glossary at [`docs/EXPRESSION-LANGUAGE-GLOSSARY.md`](docs/EXPRESSION-LANGUAGE-GLOSSARY.md) defines expression, template, context, resource, resource limit, evaluation, timeout, cancellation, concurrency, state isolation, sandbox and related terms used throughout the demo.

## JEXL-002-T06 — Concurrent execution and state isolation

The renderer uses a configurable bounded number of evaluation workers (provisional default: four) with a zero-capacity handoff queue. Each render creates its own JEXL context, while the validated `RenderingContext` is an immutable defensive snapshot. Work submitted beyond worker capacity is rejected rather than queued without bound. This bounds concurrent in-process evaluations; it does not impose hard per-task CPU or heap limits.


## JEXL-002-T07 — Resource exhaustion and recovery

Added controlled executor recovery tests for evaluation failures, cooperative timeout, non-cooperative
work occupying worker capacity, capacity recovery after task exit, and repeated short evaluations.
The tests avoid destabilizing the JVM through deliberate heap/thread exhaustion. They do not provide
hard CPU or memory isolation; process isolation with operating-system limits remains necessary for
reliable containment of hostile workloads. See `docs/TEST-PLAN.md` and `docs/RESOURCE-CONTROL-DESIGN.md`.


## JEXL-002-T08 — Execution-safety report and final regression

The consolidated execution-safety assessment is available in [`docs/EXECUTION-SAFETY-REPORT.md`](docs/EXECUTION-SAFETY-REPORT.md). It maps the agreed acceptance criteria to implemented controls and test evidence, records provisional defaults and their measurement semantics, and explicitly distinguishes caller timeout from actual task termination and resource reclamation.

The report concludes that the current bounded in-process executor is a best-effort control, not a hard CPU or heap sandbox. Strong containment of hostile or non-cooperative expressions requires a supervised process/container boundary with operating-system resource limits.

JEXL-002 T01–T08 are closed based on project-owner confirmation that `mvn clean test` passed against the T08 recovery-flowchart archive. The completed JEXL-002 baseline is 0.5.0; JEXL-002.1 logging foundation is proposed as 0.6.0 pending local verification.


## Expression compilation and reuse (JEXL-003)

`ExpressionCompiler` separates validation/compilation from evaluation. `validate(source)` performs the existing lexical/resource checks and JEXL syntax parsing without evaluating. `compile(source)` returns a reusable compiled expression. A synchronized access-ordered LRU cache bounds retained compiled expressions (default capacity: 256); pass a different capacity to tune it, or `0` to disable caching. Cache metrics expose size, capacity, compilation count, and cache hits. Cache operations are serialized to prevent duplicate concurrent compilation for the same expression.

Syntax failures use `ExpressionValidationException` with a stable error code and a source-free message. Do not expose parser internals or expression source in external error responses. Compilation and cache reuse do not bypass the existing sandbox, input limits, or bounded evaluation executor.

## JEXL-004 — JXLT template composition

The JEXL-004 capability assessment evaluated `JxltEngine.Template`, but the accepted T04 implementation uses a controlled template-tree renderer because JXLT script and interpolation scopes did not reliably expose loop variables. The renderer evaluates expressions through the existing restricted `JexlEngine`. It supports static text, `${...}` / `#{...}` interpolation, validated conditional sections, and bounded list iteration. The PoC directive subset is deliberately limited to `$$if`, `$$else`, `$$endif`, `$$for (var item : collection)`, and `$$endfor`; other script directives and external includes remain unsupported.

The capability assessment, security implications, resource-control requirements, unsupported constructs and approved JXLT decision are documented in [`docs/JEXL-004-JXLT-ASSESSMENT.md`](docs/JEXL-004-JXLT-ASSESSMENT.md).

Official references:

- [Apache Commons JEXL 3.7.1 API and JXLT overview](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/package-summary.html)
- [JxltEngine.Template API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/JxltEngine.Template.html)
- [JxltEngine API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/JxltEngine.html)
- [JEXL 3.7.1 release notes](https://commons.apache.org/proper/commons-jexl/changes.html)
- [JexlPermissions API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/introspection/JexlPermissions.html)


## JXLT reference documentation

JEXL-004 began with an evaluation of Apache Commons JEXL Template Language (JXLT). The accepted renderer now uses a controlled template tree and the restricted JEXL engine for predictable directive scoping. The capability assessment, security decision, limitations and implementation safeguards are documented in `docs/JEXL-004-JXLT-ASSESSMENT.md`.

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

See [`docs/JEXL-004-JXLT-ASSESSMENT.md`](docs/JEXL-004-JXLT-ASSESSMENT.md) and [`docs/TEST-PLAN.md`](docs/TEST-PLAN.md).

## Release documentation SOP

Every change to `RELEASE-NOTES.md` must include a file-change inventory for the complete increment, with separate **Modified**, **Added**, and **Deleted** lists. Use project-root-relative paths. Explicitly write `None` for an empty category. Keep this inventory synchronized with the actual packaged change set.

## HTML output rendering (JEXL-005-T02)

`ExpressionTemplateRenderer.render(...)` retains the original plain-text rendering behavior and is **not** an HTML-safe API. For HTML output, use `ExpressionTemplateRenderer.renderHtml(...)`, which encodes dynamic values in supported HTML text and quoted-attribute contexts and validates URL attribute values before attribute encoding. Dynamic interpolation in unquoted attributes, script/style content, comments, and unsupported markup positions is rejected. Static HTML template source remains trusted input and is not sanitized by the renderer.

See [`docs/OUTPUT-SAFETY-REPORT.md`](docs/OUTPUT-SAFETY-REPORT.md) for the security boundaries and limitations, and [`docs/USER-MANUAL.md`](docs/USER-MANUAL.md) for usage instructions. The HTML context recognizer is intentionally limited and must not be considered a complete HTML5 parser or a production security boundary.


## Plain-text output handling (JEXL-005-T03)

Use `renderPlainText(template, context)` for explicit plain-text output. It preserves special characters, markup-looking values, and LF/CRLF newline sequences; it does not HTML-escape content. The caller is responsible for delivering/displaying the result as `text/plain` (for example, `Content-Type: text/plain; charset=UTF-8`). Do not place plain-text output into an HTML document as though it were safe HTML; use `renderHtml(...)` for supported HTML output.

## Untrusted HTML input coverage (JEXL-005-T04)

The T04 regression suite exercises untrusted values in HTML text nodes, quoted attributes, URL attributes, and selected conditional sections. Text and attribute values are encoded according to their detected context; URL values additionally pass the existing URI/scheme checks. Conditional selection does not bypass output encoding. This test coverage does not expand the supported HTML contexts or remove the documented limitations of the lexical context recognizer.


## HTML output safety boundary

Use `renderHtml(...)` for supported HTML output contexts and `renderPlainText(...)` for plain text. HTML output encoding is not HTML sanitization: dynamic values are encoded or rejected by context, while static template markup is preserved and must come from a trusted, reviewed source. No limited-HTML sanitizer or allowlist is included. See `docs/OUTPUT-SAFETY-REPORT.md` for the supported contexts, deferred sanitizer capability, and production limitations.


## Tenant-context isolation (JEXL-006)

The PoC validates that immutable rendering-context snapshots, request-local render state, and context-neutral cached expressions do not leak values across tenant-labelled requests, including concurrent use of a shared renderer. These tests do not implement tenant authentication or authorization. See [`docs/TENANT-CONTEXT-ISOLATION-REPORT.md`](docs/TENANT-CONTEXT-ISOLATION-REPORT.md).
