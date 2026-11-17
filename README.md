# Standalone JEXL Expression Demo

**Version:** 0.4.0  
**Status:** Experimental — non-production  
**Purpose:** A domain-neutral console demonstration of Apache Commons JEXL 3.7.1, with a deny-by-default security configuration retained from the isolated PoC.

This project is independent of the Clinical MVP Platform and Notification module. It has no Spring Boot, database, network, filesystem, or platform-service integration.

## Requirements

- Java 21
- Maven 3.9+
- Internet access on the first Maven run to resolve dependencies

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
- `ExpressionTemplateRenderer` — minimal `${expression}` interpolation harness; not a production template language.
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
- [`RELEASE-NOTES-0.4.0-JEXL-001.md`](RELEASE-NOTES-0.4.0-JEXL-001.md) — consolidated JEXL-001 release notes and limitations.
- [`COMMIT-MESSAGE-JEXL-001.md`](COMMIT-MESSAGE-JEXL-001.md) — suggested Git commit message.
- [`docs/SECURITY-CONFIGURATION-REVIEW.md`](docs/SECURITY-CONFIGURATION-REVIEW.md) — configuration review.

A passing finite regression suite is not complete sandbox certification and does not authorize
production adoption. Resource limits, safe termination/isolation, tenant/concurrency isolation,
function allowlisting, output safety, integration, performance, and dependency/license review
remain open for later milestones. Completion of JEXL-001 closes only its T01–T09 task list.

## Next milestone

**JEXL-002 — Complexity and Resource Controls.** The next milestone should establish measurable
bounds for expression size, evaluation complexity/time, rendered output, and termination or
isolation behavior. See the deferred resource-control gate in `docs/TEST-PLAN.md`.
