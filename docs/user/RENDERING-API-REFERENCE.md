# Rendering API Reference
## 1. Purpose
This document describes the public rendering API provided by JEXL-Demo:
- `ExpressionTemplateRenderer`
- `RenderingContext`
- `ExpressionCompiler`
- `ResourceControlConfig`
It covers template syntax, rendering modes, input contracts, resource controls, lifecycle management, optional Spring integration, and the principal limitations of the implementation.
The renderer is an in-process Java component. It evaluates expressions through the project's restricted Apache Commons JEXL engine and returns rendered content as a Java `String`.
It does not deliver email, SMS, or in-app notifications. The integrating application is responsible for template governance, authentication, authorization, tenant resolution, persistence, transport, and delivery.
## 2. Package and dependencies
The rendering API is located in:
```javascript
org.xplore.bluesky.poc.notification.rendering
```
Resource-control types are located in:
```javascript
org.xplore.bluesky.poc.jexl.resource
```
The implementation uses Apache Commons JEXL 3.7.1. The core rendering components can be constructed directly without requiring a Spring application context. Optional Spring integration is provided separately.
## 3. Main API
### 3.1 ExpressionTemplateRenderer
`ExpressionTemplateRenderer` is the primary template-rendering entry point.
```javascript
public final class ExpressionTemplateRenderer implements AutoCloseable
```
It provides three rendering methods:
| Method | Purpose |
| --- | --- |
| `render(templateSource, renderingContext)` | Renders using the original plain-text rendering contract. |
| `renderPlainText(templateSource, renderingContext)` | Explicitly renders plain text without HTML interpretation or escaping. |
| `renderHtml(templateSource, renderingContext)` | Renders HTML with context-sensitive encoding of supported dynamic values. |
All three methods return a `String`.
The renderer also implements `AutoCloseable`. Its bounded execution resource must be closed when the renderer is no longer required.
### 3.2 Constructors
The available constructors are:
```javascript
public ExpressionTemplateRenderer(JexlEngine engine)

public ExpressionTemplateRenderer(
  JexlEngine engine,
  ResourceControlConfig resourceControlConfig)

public ExpressionTemplateRenderer(
  ExpressionCompiler expressionCompiler,
  ResourceControlConfig resourceControlConfig)
```
The first constructor uses `ResourceControlConfig.DEFAULT`.
The second constructor creates an `ExpressionCompiler` internally. It is retained for compatibility with callers that construct the renderer directly from a JEXL engine.
The third constructor accepts a shared compiler and resource configuration. This is the preferred constructor when the application manages the compiler separately or uses the supplied Spring integration.
The compiler and renderer must use the same resource-control configuration.
### 3.3 Basic usage
The following example constructs the restricted engine, creates the renderer, supplies a rendering context, and renders a template.
```javascript
import java.util.Map;

import org.apache.commons.jexl3.JexlEngine;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;
import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;

public class RenderingExample {

  public static void main(String[] args) {
    JexlEngine engine = RestrictedJexlEngine.create();

    try (ExpressionTemplateRenderer renderer =
           new ExpressionTemplateRenderer(engine)) {

      RenderingContext context = new RenderingContext(
        Map.of(
          "recipientName", "Alex",
          "reference", "REQ-1024"
        )
      );

      String output = renderer.renderPlainText(
        "Hello ${recipientName}, your request ${reference} is ready.",
        context
      );

      System.out.println(output);
    }
  }
}
```
Expected output:
```javascript
Hello Alex, your request REQ-1024 is ready.
```
The example uses the default resource configuration. Applications requiring different limits should construct and supply an explicit `ResourceControlConfig`.
## 4. Template syntax
The renderer supports static text, expression interpolation, conditional sections, and bounded list iteration.
### 4.1 Static text
Text without template expressions is copied to the output.
```javascript
Your request has been received.
Please retain the reference number.
```
Line endings are preserved as part of the template text.
### 4.2 Expression interpolation
Expressions are enclosed in `${...}` or `#{...}`.
```javascript
Hello ${recipientName}.
Your request reference is #{reference}.
```
Expressions are compiled and evaluated using the restricted JEXL engine through `ExpressionCompiler`.
An interpolation that evaluates to `null` fails rendering. The renderer does not silently substitute an empty string.
### 4.3 Conditional sections
Conditional sections use the following directives:
```javascript
$$if (condition)
  content rendered when the condition is true
$$else
  content rendered when the condition is false
$$endif
```
The `$$else` section is optional.
Example:
```javascript
$$if (enabled)
Hello ${recipientName}, your request is ready.
$$else
Your request is not currently enabled.
$$endif
```
The conditional expression must evaluate to a Boolean. A non-Boolean result is rejected.
Nested conditional sections are supported.
### 4.4 List iteration
List iteration uses the following syntax:
```javascript
$$for (var item : collection)
  content using the current item
$$endfor
```
The `var` keyword is optional.
Example:
```javascript
Items:
$$for (var item : items)
- ${item}
$$endfor
```
Given the context:
```javascript
RenderingContext context = new RenderingContext(
  Map.of(
    "items", List.of("Blood pressure", "Body weight", "Temperature")
  )
);
```
The rendered output is:
```javascript
Items:
- Blood pressure
- Body weight
- Temperature
```
The collection expression must resolve to an `Iterable`.
An empty collection renders no loop body. A missing collection or an expression that does not resolve to an iterable fails evaluation.
Nested list iteration and nested conditional sections are supported.
The renderer applies an aggregate iteration budget across the complete render operation. The budget is not reset for each individual loop.
### 4.5 Unsupported template constructs
The renderer implements a deliberately limited directive language. It does not provide the complete Apache Commons JEXL Template Language feature set.
Unsupported constructs include:
- Arbitrary JXLT script directives.
- External template includes.
- Direct access to arbitrary Java application objects.
- General-purpose template scripting or extension directives.
Unsupported or malformed directives are rejected during template validation or parsing.
## 5. RenderingContext
### 5.1 Purpose
`RenderingContext` defines the input boundary for a rendering operation.
```javascript
public final class RenderingContext
```
It accepts a map of variable names and values, validates the supplied data, creates defensive copies of supported nested collections, and exposes an immutable snapshot.
### 5.2 Constructors
```javascript
public RenderingContext(Map<String, ?> values)

public RenderingContext(
  Map<String, ?> values,
  ResourceControlConfig config)
```
The first constructor uses `ResourceControlConfig.DEFAULT`.
The second constructor validates the context using the supplied configuration.
The public accessor is:
```javascript
public Map<String, Object> values()
```
The returned map is unmodifiable.
### 5.3 Supported value types
The context accepts the following value types:
| Type | Supported |
| --- | --- |
| `null` | Yes |
| `Boolean` | Yes |
| `Integer` | Yes |
| `Long` | Yes |
| `Double` | Yes |
| `BigDecimal` | Yes |
| `String` | Yes |
| `List<?>` | Yes, if all nested values are supported |
| `Map<?, ?>` | Yes, with string keys and supported nested values |
| Arbitrary application objects | No |
Nested lists and maps are copied into immutable representations.
Map keys must be strings. Blank top-level variable names are rejected.
Unsupported objects, including arbitrary domain entities and application service objects, are rejected rather than exposed to expression evaluation.
### 5.4 Context example
```javascript
Map<String, Object> values = Map.of(
  "recipientName", "Alex",
  "enabled", true,
  "amount", new BigDecimal("125.50"),
  "items", List.of("A", "B", "C"),
  "request", Map.of(
    "reference", "REQ-1024",
    "status", "READY"
  )
);

RenderingContext context = new RenderingContext(values);
```
Expressions can reference supported values and nested map entries through the restricted JEXL context.
For example:
```javascript
${recipientName}
${request.reference}
${amount}
```
The actual expression operations and property access remain subject to the restricted engine configuration.
### 5.5 Validation limits
Context construction validates:
- Maximum number of top-level variables.
- Maximum string length.
- Maximum collection entry count.
- Maximum nested collection depth.
- Supported value types.
- String-only map keys.
The corresponding limits are configured through `ResourceControlConfig`.
The context is a data snapshot, not a tenant identity or authorization object. The host application must resolve tenant identity and enforce access to tenant-specific data before constructing the context.
## 6. Rendering modes and output safety
### 6.1 Plain-text rendering
Use `renderPlainText(...)` when the expected output is plain text.
```javascript
String output = renderer.renderPlainText(template, context);
```
Plain-text rendering:
- Preserves special characters.
- Does not HTML-escape dynamic values.
- Does not interpret the result as HTML.
- Preserves template line endings.
The caller is responsible for publishing or transporting the result as plain text, for example:
```javascript
Content-Type: text/plain; charset=UTF-8
```
Do not insert plain-text output into an HTML document as though it were safe HTML.
### 6.2 Original render method
`render(...)` retains the original rendering contract:
```javascript
String output = renderer.render(template, context);
```
It does not perform HTML output encoding.
Use `renderPlainText(...)` when the intended output format is explicitly plain text. Use `renderHtml(...)` when supported HTML output handling is required.
### 6.3 HTML rendering
Use:
```javascript
String output = renderer.renderHtml(template, context);
```
The HTML rendering path detects the context of each dynamic interpolation and encodes supported dynamic values.
The supported contexts are:
| Context | Handling |
| --- | --- |
| HTML text node | Encodes `&`, `<`, and `>`. |
| Quoted attribute value | Encodes HTML-sensitive characters, including quotes and backticks. |
| URL attribute value | Validates the URL and then applies attribute encoding. |
The URL attributes recognized by the implementation are:
- `href`
- `src`
- `action`
- `formaction`
- `xlink:href`
URL validation permits relative URLs and the `http`, `https`, and `mailto` schemes. Protocol-relative URLs are rejected. Invalid URL values, unsupported schemes, whitespace, and control characters are rejected.
### 6.4 Unsupported HTML contexts
Dynamic interpolation is rejected in unsupported contexts, including:
- Unquoted attribute values.
- Event-handler attributes.
- `style` attributes.
- Script content.
- Style content.
- HTML comments.
- Other markup positions that the context recognizer cannot safely identify.
### 6.5 HTML safety boundary
HTML encoding is not HTML sanitization.
The renderer does not sanitize static template markup. Static HTML must therefore come from a trusted and reviewed source.
The HTML context recognizer is deliberately limited. It is not a complete HTML5 parser, a general-purpose HTML sanitizer, or a production security boundary.
Applications must not use this API as a substitute for a complete HTML sanitization policy when accepting arbitrary user-authored HTML templates.
See `docs/technical/OUTPUT-SAFETY.md` for the detailed output-safety rules and limitations.
## 7. ExpressionCompiler
### 7.1 Purpose
`ExpressionCompiler` centralizes expression validation, compilation, and reuse.
```javascript
public final class ExpressionCompiler
```
The renderer uses this component for all embedded expression evaluation.
The compiler:
- Validates expression length.
- Validates expression complexity.
- Performs JEXL parser validation.
- Compiles expressions through the configured `JexlEngine`.
- Reuses compiled expressions through a bounded, synchronized LRU cache.
### 7.2 Constructors
```javascript
public ExpressionCompiler(
  JexlEngine engine,
  ResourceControlConfig config)

public ExpressionCompiler(
  JexlEngine engine,
  ResourceControlConfig config,
  int cacheCapacity)
```
The default cache capacity is:
```javascript
ExpressionCompiler.DEFAULT_CACHE_CAPACITY
```
Its value is `256`.
A cache capacity of zero disables expression caching.
### 7.3 Public methods
| Method | Description |
| --- | --- |
| `validate(String source)` | Validates expression limits and JEXL syntax without evaluating the expression. |
| `compile(String source)` | Validates and returns a compiled `JexlExpression`, reusing a cached result where available. |
| `cacheSize()` | Returns the current number of cached expressions. |
| `cacheCapacity()` | Returns the configured cache capacity. |
| `compilationCount()` | Returns the number of successful compilations. |
| `cacheHitCount()` | Returns the number of cache hits. |
| `clearCache()` | Clears the compiled-expression cache. |
The compiler does not evaluate expressions by itself. Evaluation occurs in the renderer using a context created for the rendering operation.
Cache reuse does not bypass expression validation or the restricted JEXL engine configuration.
### 7.4 Validation errors
Syntax and expression-limit failures use `ExpressionValidationException`.
The exception exposes a stable error code through:
```javascript
public String code()
```
Examples of error codes include:
- `JEXL_SYNTAX_INVALID`
- `EXPRESSION_LENGTH_LIMIT`
- `EXPRESSION_COMPLEXITY_LIMIT`
- `JXLT_TEMPLATE_INVALID`
The exception messages are designed not to include the original expression source or parser internals.
Applications should preserve this source-free error handling when exposing failures outside the application boundary.
## 8. ResourceControlConfig
### 8.1 Purpose
`ResourceControlConfig` is the immutable configuration record for input, expression, rendering, and execution limits.
```javascript
public record ResourceControlConfig(...)
```
The default configuration is available through:
```javascript
ResourceControlConfig.DEFAULT
```
### 8.2 Default values
| Setting | Default | Description |
| --- | --- | --- |
| `maxExpressionLength` | 4,096 | Maximum expression source length. |
| `maxContextVariables` | 50 | Maximum number of top-level context variables. |
| `maxContextStringLength` | 4,096 | Maximum context string length. |
| `maxContextNestingDepth` | 8 | Maximum nested collection depth. |
| `maxCollectionEntries` | 100 | Maximum entries in an individual context collection. |
| `maxExpressionNestingDepth` | 16 | Maximum expression nesting depth. |
| `maxExpressionTokens` | 256 | Maximum expression token count. |
| `maxExpressionOperators` | 64 | Maximum expression operator count. |
| `maxRenderedOutputLength` | 16,384 | Maximum rendered output length. |
| `executionTimeout` | 250 ms | Maximum caller wait for an execution operation. |
| `maxConcurrentEvaluations` | 4 | Maximum admitted concurrent evaluations. |
| `maxTemplateIterations` | 1,000 | Aggregate iteration budget per render. |
All integer limits must be positive. The execution timeout must be non-null and positive.
These values are defaults, not production capacity guarantees. Applications should select configuration values based on their workload and validation requirements.
### 8.3 Custom configuration
A custom configuration can be supplied when constructing the renderer and compiler.
```javascript
import java.time.Duration;

import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;

ResourceControlConfig config = new ResourceControlConfig(
  4_096,
  50,
  4_096,
  8,
  100,
  16,
  256,
  64,
  16_384,
  Duration.ofMillis(500),
  4,
  1_000
);
```
The renderer and compiler must receive the same configuration instance or equivalent configuration values.
## 9. Execution behavior and lifecycle
### 9.1 Bounded execution
Rendering is executed through a bounded executor owned by the renderer.
The executor applies:
- A configured maximum number of concurrent evaluations.
- Bounded internal worker and hand-off capacity.
- A caller-side execution deadline.
- Cancellation requests when the deadline expires or the caller is interrupted.
- Admission rejection when configured capacity is unavailable.
An operation that cannot be admitted is rejected rather than being allowed to create an unbounded queue of work.
### 9.2 Execution failures
Execution-related failures include:
| Exception | Meaning |
| --- | --- |
| `ExpressionExecutionRejectedException` | The configured execution capacity is unavailable or the executor is not accepting work. |
| `ExpressionExecutionTimeoutException` | The execution deadline was exceeded or the caller was interrupted. |
| `TemplateIterationLimitException` | The aggregate template iteration budget was exceeded. |
| `RenderedOutputLimitException` | The rendered output would exceed the configured maximum length. |
| `ExpressionValidationException` | Expression or template validation failed. |
Other invalid input and evaluation failures may be reported through `IllegalArgumentException` or other runtime exceptions, depending on the failure.
Applications should handle expected validation, capacity, and timeout failures at the appropriate application boundary.
### 9.3 Cancellation limitations
Execution deadlines and interruption provide best-effort cancellation.
Java interruption cannot forcibly terminate arbitrary non-cooperative computation. A task that ignores interruption may continue running and retain its execution admission permit until it exits.
The executor does not provide hard CPU, heap, native-memory, or operating-system process isolation.
These limits must be considered when evaluating workloads involving untrusted expressions or templates.
### 9.4 Closing the renderer
The renderer owns its bounded execution resource and implements `AutoCloseable`.
Use try-with-resources for directly constructed renderers:
```javascript
try (ExpressionTemplateRenderer renderer =
       new ExpressionTemplateRenderer(engine, config)) {

  String result = renderer.renderPlainText(template, context);
}
```
Closing the renderer requests shutdown of its execution workers. It does not guarantee termination of a computation that ignores interruption.
Do not share a renderer beyond the lifecycle of the component that owns it.
## 10. Spring integration
The project provides an optional Spring configuration adapter.
The relevant classes are:
```javascript
org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration
org.xplore.bluesky.poc.jexl.spring.JexlResourceProperties
```
`JexlSpringConfiguration` registers the following beans:
- `ResourceControlConfig`
- `JexlEngine`
- `ExpressionCompiler`
- `ExpressionTemplateRenderer`
The renderer bean is configured with `destroyMethod = "close"` so that Spring invokes its lifecycle shutdown method.
### 10.1 Importing the configuration
A consuming Spring application can import the configuration:
```javascript
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;

@Configuration
@Import(JexlSpringConfiguration.class)
public class ApplicationJexlConfiguration {
}
```
The application can then inject the renderer:
```javascript
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

@Service
@RequiredArgsConstructor
public class MessageRenderingService {

  private final ExpressionTemplateRenderer renderer;

  public String render(String template, RenderingContext context) {
    return renderer.renderPlainText(template, context);
  }
}
```
The consuming application should not independently close a Spring-managed renderer. Spring owns its lifecycle.
### 10.2 Configuration properties
Spring resource properties use the prefix:
```javascript
jexl.resource
```
The properties are bound by `JexlResourceProperties` and converted into the immutable `ResourceControlConfig`.
Example:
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
These are the implementation defaults. A consuming application can override them through its normal Spring Boot configuration sources.
## 11. Tenant isolation and application responsibilities
Each rendering operation receives a `RenderingContext` snapshot. The renderer creates request-local evaluation state and does not store tenant-specific context values in the compiled-expression cache.
This supports isolation of rendering inputs across operations, including concurrent use of a shared renderer.
It does not implement:
- Tenant identification or resolution.
- Authentication.
- Authorization.
- Tenant membership validation.
- Tenant-specific data access controls.
- Template ownership or approval.
- Persistence or delivery isolation.
The host application must enforce these responsibilities before invoking the renderer.
A tenant identifier included in a rendering context is ordinary input data. It is not proof of tenant identity or authorization.
See `docs/technical/TENANT-ISOLATION.md` for the detailed isolation boundary.
## 12. Practical usage guidance
Use the following method-selection guidance:
| Requirement | Recommended API |
| --- | --- |
| Render plain text | `renderPlainText(...)` |
| Preserve the original rendering contract | `render(...)` |
| Render supported HTML output | `renderHtml(...)` |
| Validate an expression without evaluating it | `ExpressionCompiler.validate(...)` |
| Compile and reuse an expression | `ExpressionCompiler.compile(...)` |
| Supply immutable rendering inputs | `RenderingContext` |
| Customize resource limits | `ResourceControlConfig` |
| Integrate with Spring | `JexlSpringConfiguration` |
Additional guidance:
1. Construct contexts from validated application data.
2. Do not expose arbitrary application objects to expressions.
3. Use trusted, reviewed template sources.
4. Choose the rendering method according to the actual output content type.
5. Handle validation, timeout, and capacity-rejection failures explicitly.
6. Close directly constructed renderers.
7. Keep tenant authorization and data access enforcement in the host application.
8. Do not interpret bounded in-process execution as a hard security or resource-isolation boundary.
## 13. Related documentation
| Document | Subject |
| --- | --- |
| `docs/user/USER-MANUAL.md` | User-oriented usage instructions. |
| `docs/user/CONFIGURATION-GUIDE.md` | Configuration guidance. |
| `docs/user/INSTALLATION-AND-SETUP.md` | Installation and setup. |
| `docs/technical/OUTPUT-SAFETY.md` | HTML and plain-text output behavior and limitations. |
| `docs/technical/RESOURCE-CONTROLS.md` | Resource limits and execution controls. |
| `docs/technical/TENANT-ISOLATION.md` | Context isolation and host-application responsibilities. |
| `docs/architecture/COMPONENT-DESIGN.md` | Component responsibilities and dependencies. |
| `docs/architecture/EXECUTION-MODEL.md` | Execution lifecycle, concurrency, deadlines, and cancellation. |
## 14. API stability and project status
JEXL-Demo 1.0.0 is the first versioned release of this project.
The APIs and default resource values documented here describe the implementation included in this release. The 1.0.0 version identifies the released project baseline; it does not constitute a guarantee of backward compatibility for every future change, production scalability, or suitability for hostile expression execution.
JEXL-Demo is not production-certified. Any production adoption requires a separate security assessment, a validated isolation boundary, workload-specific resource validation, and explicit approval by the adopting application owner.