# JEXL Demo Security Architecture

**Documentation story:** JEXL-DOC-001.5 — Architecture Documentation  
**Project baseline inspected:** `jexl-expression-demo` 0.8.0  
**Status:** Describes implemented controls and explicit security boundaries

## 1. Purpose and security posture

This document describes the security-relevant architecture of the JEXL Demo renderer. The project is experimental and must not be treated as a certified sandbox or as authorization to execute hostile tenant-authored expressions in a production application.

The implementation applies several defensive controls:

- Deny-by-default JEXL permissions and sandbox configuration.
- A constrained rendering-context value model.
- Per-evaluation JEXL contexts.
- Expression length and lexical complexity checks.
- Bounded in-flight rendering and caller deadline.
- Bounded rendered-output accumulation.
- Context-sensitive encoding for supported HTML interpolation contexts.
- Logging restrictions intended to prevent expression, context and output disclosure.

These controls reduce exposed capabilities and bound selected inputs and execution concurrency. They do not establish hard CPU/memory isolation or replace host-application authentication, authorization or tenant controls.

## 2. Security assets and trust boundaries

### 2.1 Assets

- Template source and compiled expressions.
- Rendering-context values supplied by the host application.
- Rendered output.
- Host JVM availability and resources.
- Tenant-specific or user-specific values supplied by a consuming application.
- Operational diagnostics.

### 2.2 Trust boundaries

1. Template author/source owner to renderer.
2. Host application to `RenderingContext`.
3. Template expression to JEXL parser and evaluator.
4. Reused compiled expression to per-evaluation context.
5. Dynamic value to HTML output context.
6. Render operation to JVM worker and resource capacity.
7. Renderer diagnostics to application logs.
8. Host application identity/tenant authorization to data supplied to the renderer.

The renderer assumes that template source is controlled by the consuming application. Static template markup is not sanitized.

## 3. JEXL engine restrictions

`RestrictedJexlEngine.create()` constructs the engine with:

| Setting | Implemented value | Role and limitation |
|---|---|---|
| JEXL permissions | `JexlPermissions.NONE` | Denies class-level permissions by default |
| Sandbox | `new JexlSandbox(false)` | Denies sandbox-controlled property/method access unless explicitly allowlisted |
| Strict mode | `true` | Strict evaluation behavior; not a security boundary by itself |
| Silent mode | `false` | Does not request silent suppression of evaluation errors; not proof that all denied operations throw |
| Debug mode | `false` | Disables debug-oriented expression metadata; not a sandbox control |

No class, property or method allowlist is configured by the inspected implementation.

Permissions and sandbox configuration are separate controls and are retained together as defense in depth. A sandbox denial may be represented as a `null` result for some tested operations. Tests must assert the observed behavior for each specific expression; a `null` result alone is not universal proof of denial.

No broad allowlist should be introduced without a narrowly scoped requirement, source review and focused security regression coverage.

## 4. Rendering-context boundary

`RenderingContext` is the input boundary between the host application and expression evaluation.

### 4.1 Accepted values

The implementation accepts:

- `null`
- `Boolean`
- `Integer`
- `Long`
- `Double`
- `BigDecimal`
- `String`
- Nested `List` values containing supported values.
- Nested `Map` values with `String` keys and supported values.

Arbitrary application objects are rejected. Callers must not expose service objects, repositories, framework beans, request objects, entity objects or other capability-bearing objects through the rendering context.

### 4.2 Copying and immutability

The constructor copies supported nested maps and lists recursively. The top-level map and nested maps/lists are exposed as unmodifiable values. This creates a snapshot of supported values and reduces accidental mutation across render requests.

The boundary does not authenticate or authorize the values. The host application remains responsible for ensuring that each supplied value is permitted for the current caller and tenant.

### 4.3 Configured limits

The default limits are:

| Control | Default |
|---|---:|
| Top-level context variables | 50 |
| String/key length (`String.length()`) | 4096 |
| Nested map/list depth | 8 |
| Entries per map/list | 100 |

These are structural input limits, not a total JVM heap quota.

## 5. Evaluation-context isolation

The implementation separates compiled expression reuse from evaluation data:

- `ExpressionCompiler` may reuse a compiled expression keyed by source text.
- `ExpressionTemplateRenderer` creates a new `MapContext` for each expression evaluation.
- The current render's values are copied into that context.
- Per-render and per-branch/loop maps are local to the render invocation.

The compiler cache does not store a tenant identity, principal, `RenderingContext` or JEXL `MapContext`.

The tenant-context isolation report and regression tests provide evidence for independent rendering inputs and contexts when the renderer/compiler are reused. This is an in-process state-isolation capability, not a complete multi-tenant security implementation.

The implementation does not provide:

- Authentication or tenant identity verification.
- Role-based or attribute-based authorization.
- Tenant-aware database access.
- Automatic propagation of tenant context across services.
- Distributed tenant isolation across application instances.

The host application must authenticate the caller, resolve tenant identity from trusted server-side information, authorize access to the requested data/template and supply only the permitted values.

## 6. Expression and execution resource controls

The renderer applies configured limits to expression source, lexical complexity, accepted context structures, loop iterations and rendered output. The complete render operation is submitted to a bounded executor.

The executor limits admitted in-flight render operations and applies a caller wait deadline. When the deadline expires, it requests cancellation with interruption. Java interruption cannot forcibly terminate arbitrary non-cooperative computation.

A task that ignores interruption can continue running and retain its worker/admission permit. When all permits are occupied, new work is rejected. This is bounded in-process concurrency and fail-closed admission, not hard CPU or heap isolation.

The output writer limits accumulated output length. It does not prevent an expression from allocating an intermediate value before that value is appended. The lexical complexity validator is not an AST cost model or runtime CPU meter.

See [Execution Model](EXECUTION-MODEL.md) for the detailed mechanics and limits.

## 7. HTML output boundary

The renderer provides explicit plain-text and HTML entry points.

- `renderPlainText(...)` does not HTML-escape values. The caller must publish the result as plain text with an appropriate media type and charset.
- The legacy `render(...)` method preserves its non-HTML-escaping behavior and must not be used as an HTML-safety API.
- `renderHtml(...)` encodes dynamic values in supported HTML text and quoted-attribute contexts.

For URL attributes (`href`, `src`, `action`, `formaction`, `xlink:href`), the encoder accepts explicit `http`, `https` and `mailto` schemes, permits relative URLs, rejects protocol-relative URLs and rejects malformed/whitespace/control-containing values.

Dynamic interpolation is rejected in script/style content, HTML comments, event-handler attributes, style attributes and unsupported attribute positions.

### 7.1 Static template trust

Static template markup is preserved. The renderer does not sanitize the template source and does not provide a generic HTML sanitizer or limited-HTML allowlist.

The HTML context detector is a constrained lexical recognizer, not a complete HTML parser. Complex or malformed markup is outside its reliable contract. Trusted template creation, review, publication and modification remain responsibilities of the consuming application.

URL scheme validation is not a host allowlist, redirect policy or guarantee that a destination is trustworthy.

## 8. Logging and diagnostic data

The project uses SLF4J as the logging API and Log4j2 as the backend.

The rendering and resource-control implementation logs operational metadata such as an evaluation identifier, template/input/output lengths, elapsed time, worker activity, queue size, cancellation-request outcome and failure category.

The logging policy prohibits recording:

- Expression source.
- Template content.
- Rendering-context values.
- Rendered output.
- Credentials, tokens or secrets.
- Unfiltered exception/provider payloads that may contain source fragments or data.

Diagnostics must remain observational and must not change evaluation or resource-control behavior. See [Logging Architecture and Conventions](../technical/LOGGING.md).

## 9. Host-application security responsibilities

A consuming application must provide controls that are outside this repository:

| Responsibility | Required host behavior |
|---|---|
| Authentication | Authenticate the caller before selecting data or rendering a template |
| Tenant resolution | Resolve tenant identity from trusted server-side state, not caller-controlled template values |
| Authorization | Authorize access to template, data and output for the authenticated principal and tenant |
| Data minimization | Supply only values needed for the particular render |
| Template governance | Restrict template creation, review, publication and modification to trusted workflows |
| Output transport | Use the correct media type and charset; never publish plain-text output as trusted HTML |
| Operational isolation | Decide whether process/container isolation is required for the threat model |
| Capacity management | Size configured limits using representative workload evidence and monitor rejection/timeout outcomes |

The Spring adapter does not implement these application responsibilities.

## 10. Explicit non-guarantees

The current architecture does not guarantee:

- Complete resistance to every JEXL introspection, reflection, operator, coercion or parser attack.
- Forced termination of arbitrary expression code.
- Hard per-evaluation CPU or heap limits.
- Isolation from all JVM-level denial-of-service conditions.
- A complete HTML parser or sanitizer.
- Authentication, authorization or tenant-aware data access.
- Distributed or cross-process tenant isolation.
- Production readiness or certification.

For hostile or non-cooperative expressions requiring guaranteed resource reclamation, use a separately supervised process/container with operating-system-enforced CPU, memory and process limits, bounded IPC and a kill/restart policy. Such a process boundary is not implemented in this project.

## 11. Related security evidence

- [Architecture Overview](ARCHITECTURE-OVERVIEW.md)
- [Component Design](COMPONENT-DESIGN.md)
- [Execution Model](EXECUTION-MODEL.md)
- [Security configuration review](../SECURITY-CONFIGURATION-REVIEW.md)
- [Security threat model](../SECURITY-THREAT-MODEL.md)
- [Tenant context isolation report](../technical/TENANT-ISOLATION.md)
- [Execution-safety report](../EXECUTION-SAFETY-REPORT.md)
- [Output-safety report](../OUTPUT-SAFETY-REPORT.md)
- [Supported content formats and output-safety policy](../JEXL-005-T01-Supported-Content-Formats-and-Output-Safety-Policy.md)
- [Resource-control design](../technical/RESOURCE-CONTROLS.md)
- [Logging conventions](../technical/LOGGING.md)

## Architecture diagrams

See the [architecture diagram catalogue](diagrams/README.md), especially [04 — Context and Tenant Isolation](diagrams/04-CONTEXT-TENANT-ISOLATION.md) and [05 — Security and Trust Boundaries](diagrams/05-SECURITY-TRUST-BOUNDARIES.md).
