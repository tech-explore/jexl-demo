# JEXL Demo Architecture Overview

**Documentation story:** JEXL-DOC-001.5 — Architecture Documentation  
**Project baseline inspected:** `jexl-expression-demo` 0.8.0  
**Runtime baseline:** Java 21; Apache Commons JEXL 3.7.1  
**Spring integration baseline:** Spring Boot 4.1.3 dependency management  
**Status:** Implementation-oriented architecture description

## 1. Purpose and scope

This document describes the architecture implemented in the JEXL Demo repository. The repository contains a standalone console demonstration and a reusable, in-process expression-rendering subsystem. It also contains an optional Spring configuration adapter that exposes the rendering components as Spring-managed beans.

The project is an experimental proof of concept. It is not a production notification service, a complete application platform, or a certified security sandbox. It does not implement authentication, authorization, tenant resolution, persistent storage, remote execution, or operating-system process isolation.

The architecture description is based on the implementation in the repository, especially the packages:

- `org.xplore.bluesky.poc.jexl.demo`
- `org.xplore.bluesky.poc.jexl.resource`
- `org.xplore.bluesky.poc.jexl.spring`
- `org.xplore.bluesky.poc.notification.rendering`

This document describes component responsibilities and boundaries. Detailed execution behavior and security boundaries are covered by the companion documents in this directory.

## 2. Architectural characteristics

| Characteristic | Implemented approach |
|---|---|
| Expression engine | Apache Commons JEXL 3.7.1 |
| Engine construction | Centralized by `RestrictedJexlEngine.create()` |
| Security posture | `JexlPermissions.NONE` plus `JexlSandbox(false)`; no allowlist is configured |
| Compilation | Centralized in `ExpressionCompiler` |
| Compiled-expression reuse | Bounded, synchronized, access-order LRU cache |
| Evaluation context | New JEXL `MapContext` for each expression evaluation |
| Rendering input | Immutable, recursively copied `RenderingContext` |
| Template processing | Renderer-owned parser and node model for text, expressions, conditionals and loops |
| Output handling | Plain-text rendering and constrained context-sensitive HTML encoding |
| Resource control | Validated limits, lexical complexity checks, bounded execution admission, caller deadline and bounded output |
| Spring integration | Optional configuration-properties and bean-registration adapter |
| Logging | SLF4J API with Log4j2 backend |

## 3. Architectural layers

### 3.1 Console demonstration

`JexlExpressionDemo` is the standalone console entry point. It demonstrates expression evaluation and the restricted engine profile using a fixed set of example values. It is separate from the template-rendering API.

The console demonstration is not the Spring Boot application entry point. The repository's Spring classes provide configuration and bean definitions for a host Spring application; the inspected source does not contain a Spring Boot application class.

### 3.2 Spring integration adapter

Package: `org.xplore.bluesky.poc.jexl.spring`

The Spring adapter contains:

- `JexlResourceProperties` — binds external settings under `jexl.resource` and converts them to the immutable core configuration.
- `JexlSpringConfiguration` — registers the resource configuration, restricted JEXL engine, compiler and renderer as Spring beans.

The core rendering and resource-control classes do not depend on Spring APIs. Spring integration is an outer adapter around those core components.

The configuration class is annotated with `@Configuration(proxyBeanMethods = false)` and `@EnableConfigurationProperties(JexlResourceProperties.class)`. A host application must make this configuration available through its normal component scanning or explicit import. The project does not provide a complete Boot application.

### 3.3 Core engine and compilation

Package: `org.xplore.bluesky.poc.notification.rendering`

- `RestrictedJexlEngine` creates the JEXL engine with the configured deny-by-default permissions and sandbox.
- `ExpressionCompiler` is the single implementation path that calls `JexlEngine.createExpression()`.
- The compiler validates source length and lexical complexity before parser validation or compilation.
- The compiler caches compiled expressions by expression source, using a bounded access-order LRU map.

The renderer depends on the compiler abstraction and does not create expressions directly during evaluation.

### 3.4 Rendering

`ExpressionTemplateRenderer` coordinates template validation, parsing, expression evaluation, output generation and execution-resource use.

It supports:

- `render(...)` — legacy rendering behavior without HTML encoding.
- `renderPlainText(...)` — explicit plain-text output behavior.
- `renderHtml(...)` — HTML output with context-sensitive encoding of dynamic interpolations.

The renderer recognizes `${...}` and `#{...}` expression interpolation and a constrained line-oriented directive language for conditional sections and iteration. It parses template directives into an internal node model before rendering.

### 3.5 Input and resource-control boundary

`RenderingContext` accepts only a defined set of scalar and nested collection values, validates their configured limits, copies nested maps/lists and exposes an unmodifiable top-level map.

Package `org.xplore.bluesky.poc.jexl.resource` contains:

- `ResourceControlConfig` — immutable validated resource-control settings and defaults.
- `ExpressionComplexityValidator` — lexical checks for delimiter nesting, token count and operator count.
- `BoundedExpressionExecutor` — bounded worker execution, admission control, caller deadline and cancellation request.
- Controlled timeout and rejection exceptions.

The renderer owns its `BoundedExpressionExecutor`. The executor is not separately registered as a Spring bean.

## 4. Runtime responsibility boundaries

| Responsibility | Owning component | Boundary |
|---|---|---|
| Engine security configuration | `RestrictedJexlEngine` | Constructs the JEXL engine; does not authenticate callers |
| Expression validation and compilation | `ExpressionCompiler` | Enforces expression-level configured checks and JEXL parser validation |
| Compiled-expression cache | `ExpressionCompiler` | Shared, bounded, tenant-neutral cache; contains no request context |
| Input validation and snapshot | `RenderingContext` | Accepts supported data values; rejects arbitrary application objects |
| Template parsing and orchestration | `ExpressionTemplateRenderer` | Owns per-render parser, node list, render state and output writer |
| Evaluation context | `ExpressionTemplateRenderer` | Creates a new `MapContext` for each expression evaluation |
| Execution admission and deadline | `BoundedExpressionExecutor` | Bounds admitted in-flight render operations and applies the caller wait deadline |
| Rendered-output length | `BoundedOutputWriter` inside renderer | Rejects output exceeding configured character limit |
| HTML interpolation encoding | `HtmlOutputEncoder` | Encodes supported text/quoted-attribute contexts and validates URL schemes |
| Spring bean construction | `JexlSpringConfiguration` | Adapts the core components to a Spring container |
| Authentication, authorization and tenant resolution | Host application | Outside this repository's rendering components |

## 5. High-level request lifecycle

A render request follows this conceptual sequence:

1. The caller supplies template source and a `RenderingContext`.
2. The renderer rejects null inputs and validates embedded expressions and template directives.
3. The renderer parses the template into an internal node list.
4. The renderer submits the complete render operation to its bounded executor.
5. The worker creates a request-local mutable copy of the immutable rendering values and a bounded output writer.
6. Text nodes are copied as literal text. Conditional and loop nodes evaluate their expressions. Interpolations are compiled through `ExpressionCompiler` and evaluated with a newly created `MapContext`.
7. For HTML output, each dynamic interpolation is encoded according to the renderer's detected output context. Unsupported contexts fail closed.
8. The bounded writer enforces the cumulative output limit.
9. The result is returned to the caller if the operation completes within the configured deadline. Otherwise, a timeout is returned and cancellation is requested; the worker may continue if the task does not cooperate with interruption.

The timeout wraps the render execution phase, including all embedded expression evaluations and template iteration. Template preflight validation and parsing occur before executor submission and are not included in that executor deadline.

## 6. Resource ownership and lifecycle

| Resource | Owner | Lifecycle |
|---|---|---|
| JEXL engine | Spring configuration in Spring usage; caller in direct-construction usage | Shared engine instance; no explicit close operation in the inspected wrapper |
| Expression compiler and cache | Spring container in Spring usage; renderer-created compiler in compatibility constructor usage | In-memory object lifecycle |
| Renderer | Caller or Spring container | Implements `AutoCloseable` |
| Bounded executor | Renderer | Created by renderer constructor; closed by `ExpressionTemplateRenderer.close()` |
| Per-render parser, node list, writer and render state | One render invocation | Created and discarded per invocation |
| `RenderingContext` snapshot | Caller/request | Immutable input object; not stored in shared renderer state |
| JEXL `MapContext` | One expression evaluation | Created for each evaluation |

In Spring usage, `JexlSpringConfiguration` declares the renderer bean with `destroyMethod = "close"`, so Spring invokes the renderer's close method when destroying the bean.

## 7. Security and isolation posture

The engine uses `JexlPermissions.NONE` and `JexlSandbox(false)` with no configured allowlist. This is a deny-by-default starting profile, not a proof of complete sandboxing.

The renderer separates reusable compiled expressions from request-specific data:

- The compiler cache stores compiled expressions keyed by source.
- The renderer creates a new `MapContext` for each expression evaluation.
- The rendering context is copied and made immutable at its input boundary.
- The shared renderer does not store a current tenant or principal.

These mechanisms do not implement authentication, authorization, tenant-aware data access, or distributed tenant isolation. The host application must establish caller identity, resolve tenant context from trusted server-side information, authorize access and supply only permitted rendering data.

The execution model is in-process. Interruption is a cancellation request, not guaranteed termination. Hard CPU/memory containment is not implemented.

See [Security Architecture](SECURITY-ARCHITECTURE.md) and [Execution Model](EXECUTION-MODEL.md).

## 8. Configuration baseline

The Spring binding prefix is `jexl.resource`. The bound values are converted to `ResourceControlConfig`, whose constructor validates positive numeric limits and a positive timeout.

The source defaults are:

| Setting | Default |
|---|---:|
| `maxExpressionLength` | 4,096 |
| `maxContextVariables` | 50 |
| `maxContextStringLength` | 4,096 |
| `maxContextNestingDepth` | 8 |
| `maxCollectionEntries` | 100 |
| `maxExpressionNestingDepth` | 16 |
| `maxExpressionTokens` | 256 |
| `maxExpressionOperators` | 64 |
| `maxRenderedOutputLength` | 16,384 |
| `executionTimeout` | 250 ms |
| `maxConcurrentEvaluations` | 4 |
| `maxTemplateIterations` | 1,000 |

These are proof-of-concept defaults, not production sizing recommendations.

## 9. Related architecture and evidence documents

- [Component Design](COMPONENT-DESIGN.md)
- [Execution Model](EXECUTION-MODEL.md)
- [Security Architecture](SECURITY-ARCHITECTURE.md)
- [Existing execution model notes](../EXECUTION-MODEL.md)
- [Resource-control design](../technical/RESOURCE-CONTROLS.md)
- [Execution-safety report](../EXECUTION-SAFETY-REPORT.md)
- [Security configuration review](../SECURITY-CONFIGURATION-REVIEW.md)
- [Security threat model](../SECURITY-THREAT-MODEL.md)
- [Tenant context isolation report](../technical/TENANT-ISOLATION.md)
- [Output-safety report](../OUTPUT-SAFETY-REPORT.md)
- [Supported content formats and output-safety policy](../JEXL-005-T01-Supported-Content-Formats-and-Output-Safety-Policy.md)
- [Spring Boot integration architecture proposal](../SPRING-BOOT-INTEGRATION-ARCHITECTURE.md)
- [Dependency-injection and configuration design](../JEXL-007.2-Dependency-Injection-and-Configuration-Design.md)
- [Logging conventions](../technical/LOGGING.md)

## 10. Scope exclusions

This document does not introduce architecture changes or claim implementation of:

- Process/container isolation or hard CPU/memory limits.
- Authentication, authorization or tenant identity management.
- Distributed execution, queues, Kafka or remote worker services.
- A complete HTML parser or HTML sanitizer.
- XML, JSON or Markdown template output.
- A production notification-delivery service.
- A full Spring Boot application entry point.

Architecture diagrams are maintained separately under JEXL-DOC-001.7.

## Architecture diagrams

The authoritative component and Spring integration views are maintained in the [architecture diagram catalogue](diagrams/README.md), especially [01 — Component Architecture](diagrams/01-COMPONENT-ARCHITECTURE.md) and [07 — Spring Boot Integration](diagrams/07-SPRING-BOOT-INTEGRATION.md).
