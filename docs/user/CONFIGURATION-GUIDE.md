# Configuration Guide
## 1. Scope
This guide documents the Spring configuration adapter included in the repository.
It does not describe a standalone Spring Boot application: the host application supplies its own application entry point and imports `JexlSpringConfiguration`.
The configuration prefix is:
`jexl.resource`
The values below are taken from the checked-in `src/main/resources/application.yml` and the defaults in `JexlResourceProperties`.
## 2. Property reference
| Property | Default | Purpose |
| --- | --- | --- |
| `jexl.resource.max-expression-length` | `4096` | Maximum expression source length |
| `jexl.resource.max-context-variables` | `50` | Maximum number of top-level context variables |
| `jexl.resource.max-context-string-length` | `4096` | Maximum permitted length for context names, map keys, and string values |
| `jexl.resource.max-context-nesting-depth` | `8` | Maximum nesting depth for supported context maps and lists |
| `jexl.resource.max-collection-entries` | `100` | Maximum entries in an individual supported collection |
| `jexl.resource.max-expression-nesting-depth` | `16` | Maximum expression nesting depth |
| `jexl.resource.max-expression-tokens` | `256` | Maximum expression token count |
| `jexl.resource.max-expression-operators` | `64` | Maximum expression operator count |
| `jexl.resource.max-rendered-output-length` | `16384` | Maximum rendered output length |
| `jexl.resource.execution-timeout` | `250ms` | Configured execution deadline |
| `jexl.resource.max-concurrent-evaluations` | `4` | Maximum concurrent evaluations admitted by the bounded execution component |
| `jexl.resource.max-template-iterations` | `1000` | Maximum template loop iterations |
These are configured limits, not guarantees of hard operating-system resource isolation.
Execution cancellation is best effort. See the User Manual's security and operational limitations.
## 3. Example YAML
Copy the settings required by the host application into its own `application.yml`:
```javascript
jexl:
  resource:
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
Spring Boot binds these values to `JexlResourceProperties`, which converts them into the immutable core `ResourceControlConfig`.
## 4. Import the configuration
Add the adapter to the host application's Spring configuration:
```javascript
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;

@Configuration
@Import(JexlSpringConfiguration.class)
public class ApplicationJexlConfiguration {
}
```
The adapter registers these beans:
| Bean type | Responsibility |
| --- | --- |
| `JexlResourceProperties` | Binds `jexl.resource` properties |
| `ResourceControlConfig` | Supplies immutable validated resource settings to the core |
| `JexlEngine` | Restricted JEXL engine |
| `ExpressionCompiler` | Expression validation and bounded compilation cache |
| `ExpressionTemplateRenderer` | Template rendering and bounded execution |
The renderer bean uses `destroyMethod = "close"` so Spring closes its owned execution resource when the application context shuts down.
## 5. Lifecycle and request data
Treat the engine, compiler, resource configuration, and renderer as application infrastructure.
Create a fresh `RenderingContext` for each rendering operation.
Do not place request-specific tenant, principal, or business data in singleton fields or shared mutable state.
The host application must authenticate requests, resolve and authorize tenant/principal context, load permitted data, govern template source, and decide how rendered output is delivered.
## 6. Validation and failure behavior
`ResourceControlConfig` validates that numeric limits are positive and that `execution-timeout` is non-null and positive.
Invalid values fail configuration conversion rather than silently becoming permissive settings.
A property being present does not itself enforce a limit: the corresponding core pipeline component must consume the resulting configuration.
Use the supported renderer/context pipeline rather than bypassing it with an independently created permissive JEXL engine.