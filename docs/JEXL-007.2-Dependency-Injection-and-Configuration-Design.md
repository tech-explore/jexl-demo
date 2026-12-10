# JEXL-007.2 — Dependency Injection and Configuration Design
**Document Version:** 0.1
**Project Version:** 0.8.19
**Documentation Release:** 0.8.19
**Maven Baseline Version:** 0.8.0
**Status:** Approved
**Platform:** Java 21, Maven, Spring Boot 4.1.3, Log4j2
**Related Task:** JEXL-007 — Spring Boot Integration and Performance Validation
---
## 1. Objective
Define the dependency injection, configuration binding, bean lifecycle and component ownership model for integrating the existing JEXL rendering platform with Spring Boot.
The integration must:
- Keep the JEXL core independent of Spring.
- Use Spring-managed singleton infrastructure components.
- Preserve request-specific rendering and evaluation state.
- Establish one expression compilation authority.
- Preserve the bounded tenant-neutral compilation cache.
- Preserve the existing deny-all sandbox.
- Preserve resource-control behavior.
- Ensure deterministic executor and renderer lifecycle management.
- Avoid duplicate JEXL engine or executor instances.
- Provide configurable resource-control settings without changing established defaults unintentionally.
## 2. Design Principles
1. Spring integration must remain a thin infrastructure layer.
2. Core JEXL classes must not depend on Spring annotations or APIs.
3. Shared infrastructure components should be singleton beans unless source verification identifies a lifecycle constraint.
4. Request-specific contexts must never be singleton beans.
5. Configuration must be centralized and validated.
6. The renderer must use `ExpressionCompiler` as its sole compilation authority.
7. Resource ownership must be explicit.
8. Existing JEXL-006 functionality and security restrictions must remain intact.
9. Constructor and factory signatures must be confirmed against source before implementation.
## 3. Proposed Component Architecture
```mermaid
flowchart TB
    A[Spring Boot Application]

    subgraph S[Spring Integration Layer]
        B[JEXL Configuration Properties]
        C[Configuration Validation]
        D[Spring Bean Registration]
        E[Bean Lifecycle Management]
    end

    subgraph J[JEXL Core Layer]
        F[Restricted JEXL Engine]
        G[Expression Compiler]
        H[Bounded Tenant-Neutral Cache]
        I[Expression Template Renderer]
        K[ResourceControlConfig]
        L[Bounded Expression Executor]
        M[Request-Specific RenderingContext]
    end

    A --> S
    B --> C
    C --> D
    D --> F
    D --> G
    D --> I
    D --> K

    F --> G
    G --> H
    G --> I
    K --> I
    I --> L
    M --> I

    E --> I
    I --> L
```
The diagram represents the target architecture. Exact construction and dependency relationships must be reconciled with existing source APIs before implementation.
## 4. Proposed Spring Bean Model
| Component | Proposed Scope | Responsibility |
| --- | --- | --- |
| Restricted JEXL engine | Singleton | Restricted engine configuration and lifecycle |
| Expression compiler | Singleton | Central expression compilation and cache access |
| Expression cache | Compiler-owned or explicitly managed | Bounded tenant-neutral compiled-expression storage |
| Expression template renderer | Singleton | Template processing and rendering |
| Resource control configuration | Singleton immutable configuration | Validated resource limits |
| Bounded expression executor | Renderer-owned in MVP | Concurrent evaluation and timeout control |
| RenderingContext | Request-specific | Immutable request input values |
### 4.1 Restricted JEXL Engine
Spring should create and configure one restricted JEXL engine instance for the integration.
Responsibilities:
- Preserve deny-all sandbox configuration.
- Preserve established engine restrictions.
- Provide the engine dependency to the compiler.
- Avoid creating multiple engine instances unintentionally.
The exact construction mechanism must be confirmed against the current `RestrictedJexlEngine` source.
### 4.2 ExpressionCompiler
The compiler should be a shared Spring-managed component.
Responsibilities:
- Provide the single compilation authority.
- Validate and compile expressions.
- Maintain or use the bounded tenant-neutral cache.
- Ensure thread-safe access.
- Avoid retaining request-specific or tenant-specific state.
The compiler must receive the restricted engine through dependency injection.
### 4.3 ExpressionTemplateRenderer
The renderer should be a shared Spring-managed component.
Responsibilities:
- Parse and process templates.
- Delegate expression compilation to `ExpressionCompiler`.
- Evaluate expressions using request-specific evaluation contexts.
- Maintain request-specific rendering state locally.
- Enforce resource limits.
- Own and close its execution executor, consistent with the existing ownership model unless source reconciliation justifies a change.
The renderer must not directly invoke `JexlEngine.createExpression()` after the approved single-compilation-authority change.
### 4.4 ResourceControlConfig
The resource-control configuration should be immutable and centrally managed.
It must preserve the existing configuration dimensions:
1. `maxExpressionLength`
2. `maxContextVariables`
3. `maxContextStringLength`
4. `maxContextNestingDepth`
5. `maxCollectionEntries`
6. `maxExpressionNestingDepth`
7. `maxExpressionTokens`
8. `maxExpressionOperators`
9. `maxRenderedOutputLength`
10. `executionTimeout`
11. `maxConcurrentEvaluations`
12. `maxTemplateIterations`
The existing `ResourceControlConfig` remains the source of truth for defaults and validation.
### 4.5 BoundedExpressionExecutor
For MVP, the executor remains owned by the renderer, consistent with the current implementation.
Responsibilities:
- Enforce configured concurrency capacity.
- Enforce execution timeout.
- Handle cancellation according to existing implementation semantics.
- Reject excess work according to the established rejection policy.
- Release resources when the renderer is closed.
Do not register an additional Spring executor bean for the same rendering workload unless the ownership model is deliberately redesigned and approved.
### 4.6 RenderingContext
`RenderingContext` must not be registered as a singleton bean.
It is created for each rendering request and contains validated, immutable, request-specific data.
No tenant or principal information may be retained in shared Spring infrastructure.
## 5. Configuration Binding Design
### 5.1 Proposed Configuration Structure
The Spring integration should expose resource-control configuration through a dedicated configuration-properties class.
The following is a proposed logical structure, not a frozen YAML contract:
```javascript
jexl:
  resource-control:
    max-expression-length: 4096
    max-context-variables: 50
    max-context-string-length: 4096
    max-context-nesting-depth: 8
    max-collection-entries: 100
    max-expression-nesting-depth: 16
    max-expression-tokens: 256
    max-expression-operators: 64
    max-rendered-output-length: 16384
    execution-timeout: 250ms
    max-concurrent-evaluations: 4
    max-template-iterations: 1000
```
The prefix and external property naming convention require final approval.
### 5.2 Existing Defaults
The existing `ResourceControlConfig.DEFAULT` values are the baseline:
| Property | Existing Default |
| --- | --- |
| maxExpressionLength | 4096 |
| maxContextVariables | 50 |
| maxContextStringLength | 4096 |
| maxContextNestingDepth | 8 |
| maxCollectionEntries | 100 |
| maxExpressionNestingDepth | 16 |
| maxExpressionTokens | 256 |
| maxExpressionOperators | 64 |
| maxRenderedOutputLength | 16384 |
| executionTimeout | 250 ms |
| maxConcurrentEvaluations | 4 |
| maxTemplateIterations | 1000 |
These defaults must not change as an incidental result of Spring integration.
### 5.3 Configuration Validation
Configuration validation must reject:
- Zero or negative limits.
- Invalid timeout values.
- Invalid concurrency values.
- Missing required configuration where no default is defined.
- Invalid type conversions.
The existing `ResourceControlConfig` validation should remain authoritative wherever practical.
Spring binding validation must not introduce a second, inconsistent interpretation of the same constraints.
## 6. Configuration and Bean Creation Sequence
```mermaid
sequenceDiagram
    participant App as Spring Boot Application
    participant Props as Configuration Properties
    participant Config as JEXL Configuration
    participant Engine as Restricted JEXL Engine
    participant Compiler as Expression Compiler
    participant Renderer as Template Renderer

    App->>Props: Bind external configuration
    Props->>Config: Supply validated settings
    Config->>Engine: Create restricted engine
    Config->>Compiler: Inject engine
    Config->>Renderer: Inject compiler and resource config
    Renderer-->>Config: Renderer initialized
    Config-->>App: Application context ready
```
This is the intended dependency flow. Exact bean factory method signatures remain subject to source inspection.
## 7. Bean Lifecycle and Ownership
### 7.1 Startup
1. Spring binds external configuration.
2. Configuration is validated.
3. Restricted engine is created.
4. Expression compiler is created and receives the engine.
5. Expression cache is initialized or owned by the compiler.
6. Renderer is created and receives the compiler and resource configuration.
7. Renderer initializes its owned executor.
8. Application context becomes ready.
### 7.2 Runtime
- Shared infrastructure beans remain available.
- Each request creates its own `RenderingContext`.
- Each evaluation creates its own evaluation context.
- Renderer-local output and directive state remain request-specific.
- No mutable current-tenant state is held in shared beans.
### 7.3 Shutdown
- Spring closes the renderer bean.
- Renderer closes its owned execution executor.
- Other components are closed only if they actually own closeable resources.
- Shared infrastructure must not be closed prematurely.
The current executor shutdown implementation must be inspected. Graceful shutdown must not be assumed.
## 8. Dependency Injection and Thread Safety
The following must be verified:
| Component | Expected Behavior |
| --- | --- |
| Restricted engine | Safe shared use under supported JEXL operations |
| Expression compiler | Thread-safe concurrent compilation |
| Cache | Thread-safe bounded storage |
| Renderer | Safe concurrent reuse |
| ResourceControlConfig | Immutable |
| Executor | Bounded concurrency |
| RenderingContext | Independent per request |
| Evaluation context | Independent per evaluation |
Spring singleton scope does not itself make an object thread-safe. Each component's actual mutable state and concurrency behavior must be verified.
## 9. Logging and Diagnostics
The integration must use the existing Log4j2 configuration.
Required diagnostic considerations:
- Startup configuration summary.
- Invalid configuration reporting.
- Expression compilation failures.
- Execution timeout.
- Executor rejection.
- Renderer shutdown.
- Unexpected evaluation failures.
Do not log sensitive request context values, tenant secrets, principal data or complete rendered clinical content.
Logging must not become a source of cross-tenant data leakage.
## 10. Proposed Package Structure
The final package structure must follow the existing repository conventions.
The preferred logical separation is:
- Spring integration configuration and properties.
- Core engine and compiler.
- Rendering and template processing.
- Resource-control implementation.
- Request-specific rendering context.
Do not move existing core classes merely to make the package structure resemble the proposed diagram.
## 11. Compatibility and Migration
The Spring integration must preserve existing core functionality.
Before changing constructors or factories:
1. Identify every current construction point.
2. Identify direct users of `ExpressionTemplateRenderer`.
3. Identify direct users of `ExpressionCompiler`.
4. Identify tests and examples relying on current APIs.
5. Decide whether compatibility constructors are required.
6. Avoid creating duplicate engines, compilers or executors during migration.
The approved compiler delegation change must be incorporated without changing template syntax or rendering semantics.
## 12. Verification Checklist
| ID | Verification |
| --- | --- |
| DI-01 | Spring Boot 4.1.3 dependency compatibility |
| DI-02 | Java 21 compatibility |
| DI-03 | Maven dependency management |
| DI-04 | Restricted engine bean creation |
| DI-05 | Compiler bean creation |
| DI-06 | Single compilation authority |
| DI-07 | Renderer bean creation |
| DI-08 | Resource-control property binding |
| DI-09 | Configuration validation |
| DI-10 | Existing defaults preserved |
| DI-11 | Executor ownership preserved |
| DI-12 | Renderer lifecycle integration |
| DI-13 | No duplicate engine/executor |
| DI-14 | No request-specific singleton state |
| DI-15 | Log4j2 integration |
| DI-16 | Existing JEXL-006 regression compatibility |
## 13. Implementation Sequence
1. Inspect existing source and all construction call sites.
2. Confirm the engine, compiler and renderer APIs.
3. Confirm cache ownership and lifecycle.
4. Confirm executor ownership and close semantics.
5. Confirm `ResourceControlConfig` defaults and validation.
6. Finalize configuration-property names and types.
7. Finalize Spring bean dependency graph.
8. Implement configuration binding and validation.
9. Implement bean registration and dependency injection.
10. Integrate renderer with the compiler.
11. Verify shutdown behavior.
12. Run focused Spring integration tests.
13. Run existing JEXL regression tests.
No constructor signatures, property contracts or source changes should be finalized before source reconciliation.
## 14. Acceptance Criteria
- Spring Boot 4.1.3 integration works with Java 21 and Maven.
- JEXL core remains Spring-independent.
- Engine, compiler and renderer are correctly registered and injected.
- Renderer uses the single compilation authority.
- Resource-control configuration binds and validates correctly.
- Existing defaults remain unchanged.
- Renderer owns and closes its executor according to the verified lifecycle.
- Request-specific contexts remain independent.
- No duplicate engine or executor is created.
- Log4j2 remains the logging implementation.
- Existing JEXL-006 functionality and tests remain intact.
## 15. Approval
**Status:** Approved
**Document Version:** 0.1
**Approval Date:** 25 November 2026
This design is approved as the implementation baseline for JEXL-007.2.
Approval confirms the intended dependency-injection, configuration, component-ownership and lifecycle design. It does not represent implementation completion or successful integration testing.
The following implementation constraints remain mandatory:
1. The JEXL core must remain independent of Spring.
2. `ExpressionCompiler` must be the single expression-compilation authority.
3. `ExpressionTemplateRenderer` must delegate expression compilation and validation to `ExpressionCompiler`.
4. The bounded compilation cache must remain tenant-neutral and must not retain request-specific state.
5. `RenderingContext` must remain request-specific.
6. The existing restricted engine and deny-all sandbox policy must be preserved.
7. `BoundedExpressionExecutor` remains renderer-owned for the MVP.
8. Spring lifecycle cleanup must close the renderer and, through it, the renderer-owned executor.
9. Existing configuration defaults and validation behavior must be preserved unless a separately approved change is made.
10. Existing public constructors and call sites must be reconciled before implementation changes.
The exact Spring configuration property names, constructor wiring and lifecycle annotations must be confirmed against the implementation before they are treated as final API contracts.