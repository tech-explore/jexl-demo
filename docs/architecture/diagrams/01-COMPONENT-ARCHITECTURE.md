# 01 — Component Architecture

## Purpose

Show the implemented JEXL Demo components, their dependency direction, and the boundary between the Spring adapter, Spring-independent core and consuming host application.

## Mermaid diagram

```mermaid
flowchart LR
    HOST[Host Spring application]

    subgraph SPRING[Optional Spring integration adapter]
        PROPS[JexlResourceProperties]
        CONFIG[JexlSpringConfiguration]
        RCFG[ResourceControlConfig bean]
        ENGINE[JEXL Engine bean]
        COMPILER[ExpressionCompiler bean]
        RENDERER[ExpressionTemplateRenderer bean]
        PROPS --> CONFIG
        CONFIG --> RCFG
        CONFIG --> ENGINE
        CONFIG --> COMPILER
        CONFIG --> RENDERER
    end

    subgraph CORE[Spring-independent core]
        RESTRICTED[RestrictedJexlEngine factory]
        VALIDATOR[ExpressionComplexityValidator]
        CACHE[Bounded synchronized LRU cache]
        EXECUTOR[BoundedExpressionExecutor]
        CONTEXT[RenderingContext]
        PARSER[Template parser and node model]
        ENCODER[HtmlOutputEncoder]
    end

    HOST --> CONFIG
    ENGINE --> RESTRICTED
    COMPILER --> VALIDATOR
    COMPILER --> CACHE
    COMPILER --> RESTRICTED
    RENDERER --> COMPILER
    RENDERER --> RCFG
    RENDERER --> EXECUTOR
    RENDERER --> PARSER
    RENDERER --> ENCODER
    CONTEXT --> RENDERER

    NOTE[Renderer owns and closes its executor]
    EXECUTOR -. ownership .-> NOTE
```

## Interpretation

- `JexlSpringConfiguration` registers the resource configuration, JEXL engine, compiler and renderer as Spring beans. `JexlResourceProperties` binds the external `jexl.resource` settings and converts them into `ResourceControlConfig`.
- `RestrictedJexlEngine.create()` constructs the engine used by the compiler. `ExpressionCompiler` owns the bounded cache and lexical complexity validator.
- `ExpressionTemplateRenderer` uses the injected compiler and resource configuration. It creates and owns its `BoundedExpressionExecutor`.
- `RenderingContext` supplies the immutable request input snapshot. It is not a Spring bean or tenant identity provider.
- The renderer owns the template parser/node model and uses `HtmlOutputEncoder` only for the HTML rendering path.
- The Spring adapter is optional. The core components can also be constructed directly. The repository does not contain a complete Spring Boot application class.

## Implementation references

- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlResourceProperties.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlSpringConfiguration.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfig.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/ExpressionComplexityValidator.java`
- `src/main/java/org/xplore/bluesky/poc/jexl/resource/BoundedExpressionExecutor.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RestrictedJexlEngine.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompiler.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RenderingContext.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/HtmlOutputEncoder.java`

## Related tests

- `JexlSpringConfigurationTest`
- `ExpressionCompilerTest`
- `ExpressionTemplateRendererCompilerIntegrationTest`
- `ExpressionTemplateRendererTest`

## Related documentation

- [Architecture overview](../ARCHITECTURE-OVERVIEW.md)
- [Component design](../COMPONENT-DESIGN.md)
- [Spring Boot integration diagram](07-SPRING-BOOT-INTEGRATION.md)
