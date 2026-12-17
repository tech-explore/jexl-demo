# 07 — Spring Boot Integration

## Purpose

Describe how a consuming Spring Boot application imports the optional adapter, binds resource properties, receives singleton infrastructure beans and closes the renderer-owned executor through Spring bean destruction.

## Mermaid diagram

```mermaid
sequenceDiagram
    autonumber
    participant Host as Host Spring Boot application
    participant AC as Spring ApplicationContext
    participant Props as JexlResourceProperties
    participant Config as JexlSpringConfiguration
    participant RConfig as ResourceControlConfig
    participant Engine as JEXL Engine
    participant Compiler as ExpressionCompiler
    participant Renderer as ExpressionTemplateRenderer
    participant Executor as Renderer-owned BoundedExpressionExecutor

    Host->>AC: Start context with JexlSpringConfiguration imported or scanned
    AC->>Props: Bind jexl.resource properties
    AC->>Config: Process configuration and enable configuration properties
    Config->>RConfig: Create validated immutable resource config bean
    Config->>Engine: Create restricted JEXL engine bean
    Config->>Compiler: Create compiler with engine and resource config
    Config->>Renderer: Create renderer with compiler and resource config
    Renderer->>Executor: Construct owned bounded executor
    Note over AC,Renderer: Renderer bean declares destroyMethod close
    AC-->>Host: Complete host application context startup

    Host->>AC: Begin application context shutdown
    AC->>Renderer: Invoke configured close destruction method
    Renderer->>Executor: Call close
    Executor->>Executor: Call shutdownNow
    Executor->>Executor: Cancel returned queued tasks and release permits
    Note over Executor: Running work receives interruption. Termination is not guaranteed for non-cooperative work
    AC-->>Host: Complete bean destruction sequence
```

## Interpretation

- A host Spring Boot application must make `JexlSpringConfiguration` available through component scanning or explicit import. This repository supplies the adapter but does not contain a complete Boot application entry point.
- `JexlResourceProperties` binds the `jexl.resource` prefix. `toResourceControlConfig()` creates the validated immutable core configuration.
- `JexlSpringConfiguration` registers beans for `ResourceControlConfig`, `JexlEngine`, `ExpressionCompiler` and `ExpressionTemplateRenderer`.
- The Spring-managed renderer receives the Spring-managed compiler and resource configuration. The renderer constructs and owns its `BoundedExpressionExecutor`.
- The renderer bean declares `@Bean(destroyMethod = "close")`. When Spring destroys the bean, `ExpressionTemplateRenderer.close()` delegates to `BoundedExpressionExecutor.close()`, which calls `shutdownNow()` and cancels queued tasks returned by the executor.
- The shutdown implementation does not wait for graceful termination. Interruption cannot guarantee that non-cooperative expression work terminates.
- Directly constructed renderers are not managed by Spring automatically; their caller is responsible for closing them.

## Implementation references

- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlResourceProperties.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlSpringConfiguration.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfig.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java` — constructor and `close`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/BoundedExpressionExecutor.java` — constructor and `close`

## Related tests

- `JexlSpringConfigurationTest` — bean creation, property binding, defaults, shared compiler injection and renderer-owned executor close on context shutdown
- `ConcurrencyLifecycleAcceptanceTest` — renderer shutdown behavior

## Related documentation

- [Architecture overview](../ARCHITECTURE-OVERVIEW.md)
- [Component design](../COMPONENT-DESIGN.md)
- [Component design](../COMPONENT-DESIGN.md)
