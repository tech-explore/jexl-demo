# Security Threat Model — Initial JEXL PoC

## Assets

- Template source and compiled expressions.
- Rendering input values.
- Tenant-specific data.
- Rendered notification content.
- Host application process and runtime.

## Trust boundaries

1. Template author to template validator.
2. Template source to expression parser/evaluator.
3. Trusted rendering coordinator to expression context.
4. One tenant's rendering request to another tenant's data.
5. Expression evaluation to host JVM resources.

## Threats

- Unauthorized class, property or method access.
- Reflection or classloader escape attempts.
- Access to objects accidentally placed in the context.
- Excessive computation, iteration, nesting or output.
- Mutable shared state and cross-request leakage.
- Error messages disclosing sensitive values or implementation details.
- HTML/script injection through rendered values.

## Initial mitigations

- Start with `JexlPermissions.NONE`.
- Expose only immutable, purpose-built scalar/map/list data.
- Do not expose application objects or services.
- Keep each evaluation context request-scoped.
- Validate input and template sizes before evaluation.
- Normalize errors; never include rendered content or sensitive values in logs.
- Treat engine permissions as one layer, not a complete sandbox.

## Explicit limitation

This initial PoC runs in-process. In-process restrictions do not provide the same isolation as a separate operating-system process or container. If hostile tenant-authored templates are in scope and robust CPU/memory containment cannot be demonstrated, evaluate an isolated rendering worker before production approval.


### Introspection controls

The PoC configures `JexlPermissions.NONE` together with `JexlSandbox(false)`. The sandbox
denies class property/method access unless explicitly allowlisted. The current PoC has no
allowlist. This is defense in depth, not a claim of a complete sandbox: operators, coercion,
collection handling, parser behavior, resource consumption, and all future allowlist entries
require separate adversarial tests. Do not expose application objects or Spring-managed
objects to the expression context.


## Regression evidence and remaining gaps

The expanded test suite probes String and numeric `getClass()` access, String method invocation, and collection method invocation. The expected sandbox denial for the tested `getClass()` expression is a `null` result in the current JEXL configuration. This behavior is specific to the tested expression and does not establish complete reflection resistance.

The rendering-context boundary rejects arbitrary application objects and recursively freezes supported scalar maps/lists. This reduces the exposed object surface but does not replace adversarial testing of JEXL syntax, namespaces, constructors, static access, resource consumption, or concurrency isolation. No production security claim should be made until these gaps are addressed and the full suite is executed on the target Java/JEXL runtime.
