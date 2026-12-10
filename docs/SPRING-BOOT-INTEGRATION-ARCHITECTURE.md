# **Spring Boot Integration Architecture**

**Document ID:** JEXL-007.1
**Version:** 1.1
**Status:** Proposed Revision — Retains Approved v1.0 Decisions
**Date:** 23 November 2026
**Project:** JEXL Demo
**Target Framework:** Spring Boot 4.1.3
**Java Version:** 21
**Build System:** Maven
---
## 1. Purpose
This document defines the integration architecture for incorporating the existing JEXL rendering component into a Spring Boot application.
The integration must provide:
- Spring-managed component configuration.
- Dependency injection and lifecycle management.
- Externalized resource-control configuration.
- Safe request-specific expression evaluation.
- Concurrent rendering support.
- Controlled execution and resource management.
- Preservation of the existing JEXL security and tenant-isolation boundaries.
This document extends the approved JEXL-007.1 v1.0 architecture by adding runtime interaction and lifecycle sequence diagrams.
The diagrams describe the intended architecture. Exact constructors, method names, bean ownership and destruction callbacks must be verified against the actual repository before implementation.
## 2. Approved Technology Baseline
| Concern | Decision |
| --- | --- |
| Java | Java 21 |
| Spring Boot | 4.1.3 |
| Build | Maven |
| Dependency management | Spring Boot parent/BOM |
| Logging | Log4j2 |
| Expression engine | Apache Commons JEXL |
| Security model | Deny-all sandbox baseline |
| Rendering context | Request-specific immutable context |
| Expression compilation | Shared, bounded, tenant-neutral cache |
| Integration style | Thin Spring integration layer |
Spring Boot 4.1.3 is the fixed target for JEXL-007.
The existing JEXL core must remain independent of Spring Framework dependencies.
## 3. Architectural Principles
### 3.1 Separation of Core and Integration
The architecture has two logical layers:
**JEXL Core**
Responsible for:
- Restricted JEXL engine configuration.
- Expression compilation.
- Compiled-expression caching.
- Template rendering.
- Rendering-context validation.
- Execution resource controls.
- Tenant-context isolation.
**Spring Integration Layer**
Responsible for:
- Spring configuration.
- Bean registration.
- Configuration-property binding.
- Dependency injection.
- Application lifecycle integration.
- Spring-specific exception and application integration where required.
The core layer must not depend on Spring Boot or Spring Framework classes.
### 3.2 Component Lifecycle
Spring-managed components should be registered as beans using Java configuration.
The Spring integration layer must not introduce duplicate engine instances or unintended compiler caches.
The intended singleton components are:
- Restricted JEXL engine.
- Expression compiler.
- Template renderer.
The bounded executor's ownership must be established from the actual implementation before finalizing bean registration.
### 3.3 Security and Tenant Isolation
The following invariants must remain unchanged:
1. The JEXL sandbox remains deny-all by default.
2. Compiled expressions must not contain tenant-specific evaluation data.
3. Each rendering request receives its own `RenderingContext`.
4. Each expression evaluation uses an isolated evaluation context.
5. Shared singleton components must not retain the current tenant, principal or request context.
6. Authentication and authorization remain the responsibility of the host application.
7. Tenant identity must originate from trusted server-side context.
### 3.4 Resource Management
Resource controls must remain bounded.
The integration must account for:
- Maximum expression execution time.
- Executor capacity.
- Concurrent execution limits.
- Queue or admission policy.
- Rendering input and output limits.
- Application shutdown behaviour.
The Spring integration must not weaken the existing core resource-control defaults.
## 4. Logical Component Architecture
The intended component relationships are:
```mermaid
flowchart TB
    APP["Spring Boot Application"]

    subgraph SI["JEXL Spring Integration Layer"]
        direction TB
        CONFIG["JEXL Spring Configuration"]
        PROPS["Configuration Properties<br/>jexl.*"]
        BEANS["Spring Bean Registration<br/>Dependency Injection"]
        LIFECYCLE["Bean Lifecycle Management"]

        CONFIG --- PROPS
        CONFIG --> BEANS
        BEANS --> LIFECYCLE
    end

    subgraph CORE["JEXL Core Layer — Spring Independent"]
        direction TB

        ENGINE["Restricted JEXL Engine<br/>Deny-All Sandbox"]
        COMPILER["Expression Compiler<br/>Bounded Tenant-Neutral Cache"]
        RENDERER["Expression Template Renderer"]
        CONTEXT["Rendering Context<br/>Immutable Request-Specific Data"]
        RESOURCE["Resource Control Configuration"]
        EXECUTOR["Bounded Expression Executor"]

        ENGINE --> COMPILER
        COMPILER --> RENDERER
        CONTEXT --> RENDERER
        RESOURCE --> EXECUTOR
        RENDERER --> EXECUTOR
    end

    APP --> SI
    SI --> CORE

    BEANS -. "Registers and injects" .-> ENGINE
    BEANS -. "Registers and injects" .-> COMPILER
    BEANS -. "Registers and injects" .-> RENDERER
    PROPS -. "Binds configuration" .-> RESOURCE
    LIFECYCLE -. "Manages lifecycle according to ownership" .-> RENDERER

    classDef spring fill:#e8f1ff,stroke:#3973ac,color:#17365d
    classDef core fill:#e9f5ec,stroke:#438653,color:#204d2b
    classDef resource fill:#fff2df,stroke:#c58a32,color:#704b13

    class APP,CONFIG,PROPS,BEANS,LIFECYCLE spring
    class ENGINE,COMPILER,RENDERER,CONTEXT core
    class RESOURCE,EXECUTOR resource
```
This is a logical view. The final package structure and actual bean relationships must follow the repository's existing packages and constructors.
## 5. Spring Configuration Architecture
### 5.1 Configuration Responsibilities
The Spring configuration layer must:
- Register the restricted engine.
- Register the shared expression compiler.
- Register the template renderer.
- Bind and validate externalized JEXL properties.
- Establish the executor lifecycle strategy.
- Avoid duplicate instances.
- Support application-level bean overrides where appropriate.
### 5.2 Configuration Properties
The external configuration prefix is:
`jexl`
The exact property names, defaults and validation constraints must be derived from the existing `ResourceControlConfig` and related implementation.
Illustrative configuration:
```javascript
jexl:
  enabled: true
  resource-control:
    # Final property names and values must match
    # the existing ResourceControlConfig.
```
The example is intentionally not a final property schema.
### 5.3 Bean Registration
Use Java-based Spring configuration.
The intended dependency relationships are:
```javascript
RestrictedJexlEngine
        |
        v
ExpressionCompiler
        |
        v
ExpressionTemplateRenderer
```
If the executor is owned internally by the renderer, it must not also be registered as an independently managed bean unless the implementation explicitly supports that arrangement.
If the executor is independently managed by Spring, its lifecycle must be registered and coordinated separately.
## 6. Runtime Interaction and Sequence Diagrams
The following diagrams describe the expected interactions. They are architecture-level diagrams, not assertions that the repository already implements every illustrated method.
### 6.1 Application Startup and Spring Bean Lifecycle
**Objective:** Show configuration binding, bean creation, dependency resolution and lifecycle ownership.
```mermaid
sequenceDiagram
    autonumber
    participant App as Spring Boot Application
    participant AC as ApplicationContext
    participant Config as JEXL Configuration
    participant Engine as Restricted JEXL Engine
    participant Compiler as Expression Compiler
    participant Renderer as Template Renderer

    App->>AC: Start application context
    AC->>Config: Instantiate configuration
    AC->>Config: Bind and validate JEXL properties

    Note over AC,Config: Spring discovers bean definitions

    AC->>Config: Invoke engine bean factory
    Config->>Engine: Construct restricted engine
    Engine-->>AC: Return engine bean

    AC->>Config: Invoke compiler bean factory
    Config->>Compiler: Construct compiler with engine
    Compiler-->>AC: Return compiler bean

    AC->>Config: Invoke renderer bean factory
    Config->>Renderer: Construct renderer with compiler
    Renderer-->>AC: Return renderer bean

    Note over AC,Renderer: Dependencies resolved and singleton beans initialized

    AC-->>App: Application context refreshed
    App->>App: Application ready
```
**Lifecycle notes:**
- Spring controls bean creation and dependency resolution.
- The configuration class supplies bean definitions and factory methods.
- Constructor dependencies determine the creation order.
- Spring completes context initialization before the application is considered ready.
- The executor is omitted from this diagram because its ownership must first be verified.
### 6.2 Request-Time Expression Rendering
**Objective:** Show the normal rendering path from an application request to the rendered response.
```mermaid
sequenceDiagram
    autonumber
    participant Client as Client
    participant Controller as REST Controller
    participant Service as Application Service
    participant Context as RenderingContext
    participant Renderer as Template Renderer
    participant Compiler as Expression Compiler
    participant Engine as Restricted JEXL Engine

    Client->>Controller: Submit rendering request
    Controller->>Service: Invoke rendering operation

    Service->>Service: Authenticate and authorize request
    Service->>Context: Create request-specific context

    Service->>Renderer: Render template with context
    Renderer->>Compiler: Obtain compiled expression

    alt Expression cache hit
        Compiler-->>Renderer: Return cached expression
    else Expression cache miss
        Compiler->>Engine: Compile expression
        Engine-->>Compiler: Return compiled expression
        Compiler->>Compiler: Store compiled expression
        Compiler-->>Renderer: Return compiled expression
    end

    Renderer->>Renderer: Create isolated evaluation context
    Renderer->>Renderer: Evaluate expression
    Renderer-->>Service: Return rendered output

    Service-->>Controller: Return rendering result
    Controller-->>Client: HTTP response
```
**Important boundaries:**
- Authentication and authorization occur before the rendering context is created.
- The context belongs to the individual request.
- The compiler cache contains compiled expression structures, not tenant-specific values.
- The engine evaluates expressions under the existing restricted security configuration.
### 6.3 Concurrent Multi-Tenant Rendering
**Objective:** Demonstrate that a shared Spring-managed renderer can serve multiple tenants without sharing request-specific evaluation state.
```mermaid
sequenceDiagram
    autonumber
    participant T1 as Tenant A Request
    participant T2 as Tenant B Request
    participant Renderer as Shared Renderer
    participant Cache as Shared Compiler Cache
    participant ContextA as Context A
    participant ContextB as Context B
    participant EvalA as Evaluation Context A
    participant EvalB as Evaluation Context B

    par Tenant A rendering
        T1->>ContextA: Create request-specific context
        T1->>Renderer: Render with Context A
        Renderer->>Cache: Obtain compiled expression
        Cache-->>Renderer: Return compiled expression
        Renderer->>EvalA: Create isolated evaluation context
        Renderer->>EvalA: Evaluate with Context A
        EvalA-->>Renderer: Tenant A result
        Renderer-->>T1: Return Tenant A output
    and Tenant B rendering
        T2->>ContextB: Create request-specific context
        T2->>Renderer: Render with Context B
        Renderer->>Cache: Obtain compiled expression
        Cache-->>Renderer: Return compiled expression
        Renderer->>EvalB: Create isolated evaluation context
        Renderer->>EvalB: Evaluate with Context B
        EvalB-->>Renderer: Tenant B result
        Renderer-->>T2: Return Tenant B output
    end

    Note over Cache,EvalB: Shared compiled expression does not imply shared evaluation data
```
**Expected guarantees:**
- The renderer can be shared.
- The compiler cache can be shared.
- The compiled expression remains tenant-neutral.
- Each request has a distinct rendering context.
- Each evaluation has its own evaluation context.
- No mutable current-tenant state is stored in shared components.
### 6.4 Expression Compilation Cache Interaction
**Objective:** Show cache-hit and cache-miss behaviour independently of request-specific evaluation.
```mermaid
sequenceDiagram
    autonumber
    participant Renderer as Template Renderer
    participant Compiler as Expression Compiler
    participant Cache as Bounded Expression Cache
    participant Engine as Restricted JEXL Engine

    Renderer->>Compiler: Request expression compilation
    Compiler->>Cache: Lookup expression source

    alt Cache hit
        Cache-->>Compiler: Return compiled expression
        Compiler-->>Renderer: Return compiled expression
    else Cache miss
        Cache-->>Compiler: No matching entry
        Compiler->>Engine: Compile expression
        Engine-->>Compiler: Compiled expression
        Compiler->>Cache: Insert compiled expression
        opt Cache capacity exceeded
            Cache->>Cache: Evict according to cache policy
        end
        Compiler-->>Renderer: Return compiled expression
    end

    Note over Cache: Cache stores compiled expression structures only
```
**Cache invariants:**
- Cache keys must be tenant-neutral.
- Cache entries must not contain request-specific values.
- Cache capacity must remain bounded.
- Separate compiler instances must retain separate cache state unless the implementation explicitly defines otherwise.
- The actual eviction policy must match the existing implementation.
### 6.5 Resource-Control and Execution Timeout
**Objective:** Show how bounded execution protects the application from excessive or long-running expression evaluations.
```mermaid
sequenceDiagram
    autonumber
    participant Renderer as Template Renderer
    participant Executor as Bounded Executor
    participant Worker as Execution Worker
    participant Result as Rendering Result

    Renderer->>Executor: Submit rendering task

    alt Execution capacity available
        Executor->>Worker: Admit task
        Worker->>Worker: Evaluate expression

        alt Evaluation completes before deadline
            Worker-->>Executor: Return result
            Executor-->>Renderer: Successful completion
            Renderer-->>Result: Return rendered output
        else Execution deadline exceeded
            Renderer->>Executor: Enforce execution deadline
            Executor->>Worker: Apply timeout handling
            Executor-->>Renderer: Timeout result or exception
            Renderer-->>Result: Propagate rendering failure
        end
    else Execution capacity exhausted
        Executor-->>Renderer: Reject task
        Renderer-->>Result: Propagate capacity failure
    end
```
**Implementation considerations:**
- Admission and rejection behaviour must match the actual executor.
- Execution deadlines must be enforced by the execution mechanism, not merely by measuring elapsed time after completion.
- Cancellation must not be represented as guaranteed termination of arbitrary Java code.
- Timeout and rejection exceptions must be mapped consistently by the integration layer.
- The actual implementation must be inspected to confirm interruption, cancellation and worker recovery behaviour.
### 6.6 Application Shutdown and Resource Cleanup
**Objective:** Show the intended shutdown sequence when the renderer owns the bounded executor.
```mermaid
sequenceDiagram
    autonumber
    participant AC as Spring ApplicationContext
    participant Renderer as Template Renderer
    participant Executor as Bounded Executor

    AC->>AC: Begin application context shutdown
    AC->>Renderer: Invoke configured destruction callback
    Renderer->>Executor: close()

    Executor->>Executor: Stop accepting new tasks
    Executor->>Executor: Initiate graceful shutdown

    alt Existing tasks terminate within shutdown timeout
        Executor-->>Renderer: Shutdown completed
    else Shutdown timeout expires
        Executor->>Executor: shutdownNow()
        Executor-->>Renderer: Forced shutdown attempted
    end

    Renderer-->>AC: Destruction callback completed
    AC->>AC: Complete context shutdown
```
**Lifecycle rules:**
1. The renderer may close the executor only if it owns the executor.
2. Spring must have a valid destruction callback for the renderer, such as an applicable `close()` method inferred by Spring or an explicitly configured destroy method.
3. If the executor is a separate Spring bean, Spring should manage its destruction independently.
4. The executor should stop accepting new tasks before shutdown.
5. Graceful shutdown should be attempted before forced shutdown where supported.
6. The shutdown timeout and interruption behaviour must be explicitly defined and tested.
7. Shutdown must not result in duplicate resource ownership or double-close defects.
## 7. Executor Ownership Decision
The executor ownership model must be confirmed before JEXL-007.2 implementation.
### Option A — Renderer-Owned Executor
The renderer creates and closes its executor.
Advantages:
- Simple ownership.
- Executor remains an implementation detail.
- Renderer controls execution and cleanup together.
Requirements:
- Renderer must expose a valid lifecycle method.
- Spring must invoke the renderer's destruction callback.
- No other bean may independently close the same executor.
### Option B — Spring-Owned Executor
The executor is registered as its own Spring bean and injected into the renderer.
Advantages:
- Independent configuration.
- Explicit Spring lifecycle management.
- Easier reuse when multiple components genuinely need the executor.
Requirements:
- Renderer must not independently destroy a Spring-owned executor.
- Spring must coordinate destruction order.
- Executor configuration and lifecycle must be centralized.
**Provisional recommendation:** Use Option A if the existing renderer already owns the executor and no other component requires it. Otherwise, use Option B.
Do not change existing executor ownership merely to make the Spring configuration look simpler.
## 8. Package and Dependency Boundaries
The final package structure must be based on the existing repository.
The logical separation should be:
```javascript
Existing JEXL Core
    |
    +-- Restricted engine
    +-- Expression compiler
    +-- Template renderer
    +-- Rendering context
    +-- Resource control

Spring Integration
    |
    +-- Configuration properties
    +-- Auto-configuration / Java configuration
    +-- Bean registration
    +-- Lifecycle integration
```
Dependency direction:
```javascript
Spring Integration  --->  JEXL Core
JEXL Core           -X->  Spring Integration
```
The core must not import Spring classes.
## 9. Logging and Observability
The integration should use the existing logging conventions.
Requirements:
- Use the project's selected Log4j2 configuration.
- Avoid introducing competing SLF4J providers.
- Do not log sensitive rendering-context values.
- Do not log full tenant-specific input data by default.
- Include useful execution and failure diagnostics.
- Keep metrics independent of sensitive context content.
Potential metrics include:
- Rendering request count.
- Rendering success and failure count.
- Expression compilation count.
- Cache hit and miss count.
- Execution timeout count.
- Executor rejection count.
- Rendering latency.
- Active and queued execution count, where supported.
Metrics must not expose tenant-specific clinical or personal data.
## 10. JEXL-007 Implementation Breakdown
| Task | Scope |
| --- | --- |
| JEXL-007.1 | Integration architecture and interaction diagrams |
| JEXL-007.2 | Spring configuration, dependency injection and properties |
| JEXL-007.3 | Request and concurrent execution integration |
| JEXL-007.4 | Performance benchmarking |
| JEXL-007.5 | Resource and scalability validation |
| JEXL-007.6 | Integration and regression acceptance |
### JEXL-007.2 — Dependency Injection and Configuration
Implementation must cover:
- Spring configuration class.
- Engine bean registration.
- Compiler bean registration.
- Renderer bean registration.
- Resource-control property binding.
- Configuration validation.
- Conditional configuration and override strategy.
- Executor ownership and lifecycle integration.
- Spring application-context tests.
### JEXL-007.3 — Request and Concurrent Execution
Implementation must cover:
- Rendering invocation from Spring-managed services.
- Request-specific `RenderingContext` creation.
- Concurrent rendering.
- Exception propagation.
- Tenant isolation.
- Executor lifecycle and resource management.
### JEXL-007.4 — Performance Benchmarking
Measure:
- Cold compilation.
- Cached compilation.
- Rendering throughput.
- Single-thread performance.
- Multi-thread performance.
- p50, p95 and p99 latency.
- Cache hit and miss behaviour where measurable.
### JEXL-007.5 — Resource and Scalability Validation
Validate:
- CPU and memory behaviour.
- Executor saturation.
- Execution timeout.
- Large input and output boundaries.
- Sustained load.
- Failure and recovery.
- Application shutdown under load.
### JEXL-007.6 — Integration and Regression Acceptance
Validate:
- Spring application-context startup.
- Bean lifecycle.
- Configuration binding and validation.
- Concurrent integration.
- Timeout and rejection behaviour.
- JEXL-006 regression tests.
- Performance and resource-control acceptance.
## 11. Acceptance Criteria
JEXL-007 integration architecture is considered complete when:
1. The Spring integration layer is separated from JEXL core.
2. Spring Boot 4.1.3 and Java 21 are used.
3. Engine, compiler and renderer bean relationships are documented.
4. Configuration binding and validation responsibilities are defined.
5. Executor ownership is explicitly established.
6. Spring shutdown behaviour is explicitly established.
7. The six sequence diagrams are consistent with the verified implementation.
8. Existing JEXL security and tenant-isolation guarantees remain intact.
9. The architecture supports the subsequent implementation and validation tasks.
10. The architecture introduces no unnecessary redesign of the existing JEXL core.
## 12. Assumptions and Verification Gates
The following details must be verified against the actual source before implementation:
- Actual constructors and factory methods.
- Whether the renderer uses the existing `ExpressionCompiler`.
- Actual cache implementation and eviction policy.
- Actual executor creation and ownership.
- Whether the renderer implements `AutoCloseable`.
- Whether executor shutdown supports graceful termination followed by forced shutdown.
- Actual configuration fields and defaults.
- Existing package structure and Maven dependency boundaries.
No implementation behaviour should be inferred solely from these architecture diagrams.
## 13. Architecture Decision Summary
The following decisions remain part of the approved architecture baseline:
- Spring Boot 4.1.3.
- Java 21.
- Maven.
- Thin Spring integration layer.
- Spring-managed engine, compiler and renderer.
- Spring-independent JEXL core.
- Bounded tenant-neutral expression cache.
- Request-specific immutable rendering contexts.
- Isolated expression evaluation contexts.
- Existing deny-all sandbox.
- Explicit executor lifecycle management.
- No unnecessary redesign of the existing core.
The six sequence diagrams are added to make startup, request processing, concurrent execution, cache behaviour, resource controls and shutdown explicit.
## 14. Document History
| Version | Date | Description |
| --- | --- | --- |
| 1.0 | 23 November 2026 | Initial approved Spring Boot integration architecture |
| 1.1 | 23 November 2026 | Added six runtime sequence diagrams; clarified Spring bean lifecycle, dependency injection, executor ownership and shutdown verification requirements |
---
**End of Document**