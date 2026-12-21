# JEXL Demo Architecture Diagrams

**Documentation story:** JEXL-DOC-001.7 — Mermaid Diagrams
**Source baseline:** `jexl-demo-20261212-4.zip`
**Status:** Implementation-traced architecture diagrams

## 1. Purpose and authority

This directory contains the authoritative, editable Mermaid diagrams for the JEXL Demo architecture. The diagrams describe the implementation in this repository and complement, rather than replace, the architecture narratives in `docs/architecture/` and the implementation references in `docs/technical/`.

The diagrams do not introduce new runtime behavior or architecture decisions. Where a diagram identifies a host-application responsibility, that responsibility is explicitly outside this repository unless stated otherwise.

## 2. Diagram catalogue

| ID | Diagram | Primary subject | Main references |
|---|---|---|---|
| 01 | [Component Architecture](01-COMPONENT-ARCHITECTURE.md) | Core components, Spring adapter and ownership | `ARCHITECTURE-OVERVIEW.md`, `COMPONENT-DESIGN.md` |
| 02 | [Rendering Lifecycle](02-RENDERING-LIFECYCLE.md) | Template validation, parsing, execution and output | `EXECUTION-MODEL.md`, `RESOURCE-CONTROLS.md` |
| 03 | [Expression Compilation and Evaluation](03-EXPRESSION-COMPILATION-EVALUATION.md) | Validation, bounded cache, compilation and isolated evaluation context | `COMPONENT-DESIGN.md`, `TENANT-ISOLATION.md` |
| 04 | [Context and Tenant Isolation](04-CONTEXT-TENANT-ISOLATION.md) | Request-specific values and shared infrastructure | `SECURITY-ARCHITECTURE.md`, `TENANT-ISOLATION.md` |
| 05 | [Security and Trust Boundaries](05-SECURITY-TRUST-BOUNDARIES.md) | Host responsibilities, restricted engine and output boundary | `SECURITY-ARCHITECTURE.md`, `OUTPUT-SAFETY.md` |
| 06 | [Resource Control and Executor Lifecycle](06-RESOURCE-CONTROL-LIFECYCLE.md) | Admission, deadline, cancellation, capacity and close | `EXECUTION-MODEL.md`, `RESOURCE-CONTROLS.md` |
| 07 | [Spring Boot Integration](07-SPRING-BOOT-INTEGRATION.md) | Properties, bean wiring and renderer-owned executor lifecycle | `ARCHITECTURE-OVERVIEW.md`, `COMPONENT-DESIGN.md`, `LOGGING.md` |

## 3. Interpretation rules

- The Spring integration is an adapter for a host Spring application. This repository does not contain a Spring Boot application entry-point class.
- The host application is responsible for authentication, tenant resolution, authorization, data access and template governance. The renderer does not perform those functions.
- `ExpressionCompiler` cache entries are keyed by expression source and contain compiled expressions, not tenant data or evaluation contexts. The default cache capacity is 256 per compiler instance.
- Each expression evaluation creates a new JEXL `MapContext`. Reusing a compiled expression does not reuse evaluation data.
- Template validation and parsing occur before the render task is submitted to the bounded executor. The configured execution timeout is applied to the caller's wait for the submitted render operation; it is not a deadline for the preceding validation and parsing work.
- Timeout handling requests interruption. It does not guarantee termination of non-cooperative expression work.
- The executor's semaphore limits admitted in-flight operations. Its bounded internal queue is a hand-off buffer; it does not authorize additional submissions beyond the semaphore permits.
- `renderHtml(...)` applies the constrained dynamic-output encoder. `render(...)` and `renderPlainText(...)` do not HTML-escape output. Static template markup is trusted input and is not sanitized.
- Spring closes the renderer through the bean's configured `destroyMethod = "close"`. Renderer close calls `shutdownNow()` on its owned executor; the code does not perform a graceful-await-then-force sequence.

## 4. Validation and maintenance

The diagrams were prepared by inspecting the source and tests named in each diagram document. Mermaid blocks are retained as source in Markdown so they remain editable and can be rendered by GitHub-compatible Mermaid viewers.

The preparation environment did not provide a Mermaid CLI or another Mermaid rendering engine. Therefore, this package records source-level review and structural checks only; it does not claim that a rendered-image validation was executed. Re-run the Mermaid blocks through the project's chosen renderer when one is available.

When implementation changes affect a component, lifecycle, boundary or guarantee, update the corresponding diagram and its source references in the same documentation change. Do not copy diagram source into multiple architecture documents; link to the authoritative diagram file instead.
