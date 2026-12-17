# JEXL Expression Demo — User Manual
**Project version:** `0.8.0`
**Java baseline:** 21
**Expression engine:** Apache Commons JEXL `3.7.1`
**Status:** Experimental proof of concept; not approved for production use.
## 1. Purpose and audience
This manual explains how to build and run the standalone console demonstration and how to use the reusable expression and template-rendering components from a Java application.
It is intended for developers evaluating the project or integrating the rendering components into a controlled host application.
The repository provides a domain-neutral JEXL demonstration and rendering subsystem. 
The console entry point demonstrates expression evaluation. It is not a complete application service, rule-management product, or template-authoring platform.
## 2. Choose a usage path
- **Try the expression examples:** Follow [Installation and Setup](INSTALLATION-AND-SETUP.md), then run the console demo.
- **Use the rendering API:** Read the template-rendering, context, and output-safety sections below.
- **Embed the components in Spring:** Follow the Spring integration section and [Configuration Guide](CONFIGURATION-GUIDE.md).
- **Resolve a common problem:** See [Troubleshooting](TROUBLESHOOTING.md).
## 3. Console demonstration
The console entry point is:
`org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo`
From the repository root, run the fixed examples:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```
Start interactive mode:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```
The fixed mode evaluates nine predefined examples and then runs selected security probes.
The interactive mode prints the expression catalogue and a fixed set of scalar variables. Enter an expression at the `jexl>` prompt.
### 3.1 Interactive commands
| Command | Action |
| --- | --- |
| `:help` | Show the expression catalogue and commands |
| `:examples` | Show the example expressions |
| `:vars` | Show predefined variable names, values, and types |
| `:q` or `:quit` | Exit interactive mode |
### 3.2 Expression catalogue
| Pattern | Example | Purpose |
| --- | --- | --- |
| Arithmetic | `unitPrice * quantity` | Calculate a value |
| Comparison | `temperature >= lowerLimit && temperature <= upperLimit` | Check a range |
| Conditional | `score >= passMark ? 'PASS' : 'REVIEW'` | Select a result |
| Boolean logic | `isActive && attempts < maximumAttempts` | Combine conditions |
| String equality | `region == 'EU' && currency == 'EUR'` | Compare strings |
| String composition | `firstName + ' ' + lastName + ' (' + region + ')'` | Build a string |
| Regex matching | `reference =~ '^ORD-[0-9]{4}-[0-9]{4}$'` | Match a string pattern |
| Combined rule | `enabled && status == 'ACTIVE' && code =~ '^INV-[0-9]{4}$' ? 'Accepted' : 'Review'` | Combine conditions and a result |
| Numeric calculation | `(subtotal - discount) * taxRate` | Combine arithmetic operations |
Expressions are evaluated against the predefined scalar variables printed by the demo. You can copy and modify an example.
The console demo does not expose arbitrary Java application objects. Unknown variables or unsupported operations may produce a null result or a rejection, depending on the expression and engine behavior.
### 3.3 Evaluation flow
1. The demo creates the restricted JEXL engine.
2. It creates a context containing predefined scalar values.
3. JEXL parses and evaluates the expression against that context.
4. The demo prints the result or the rejection.
The security probes intentionally exercise selected class-introspection and instance-method paths. A rejection demonstrates only those tested paths under this JEXL version and configuration. It is not proof of a complete JVM sandbox.
## 4. Use the template-rendering API
The reusable rendering classes are in package:
`org.xplore.bluesky.poc.notification.rendering`
The principal components are:
- `RestrictedJexlEngine` creates the restricted JEXL engine.
- `ExpressionCompiler` validates and compiles expressions and maintains a bounded compiled-expression cache.
- `ExpressionTemplateRenderer` renders templates using a `RenderingContext`.
- `RenderingContext` validates, copies, and exposes bounded input values.
- `ResourceControlConfig` defines the resource-control settings used by the pipeline.
A typical application creates the engine, configuration, compiler, and renderer as application infrastructure, then creates a separate `RenderingContext` for each rendering operation.
Close the renderer when its owning application component is shut down; it owns execution resources.
### 4.1 Plain-text rendering
Use `renderPlainText(template, context)` when the output is plain text.
The legacy `render(template, context)` method remains available and has the same plain-text behavior.
Plain-text rendering preserves dynamic values literally, including markup-looking text, angle brackets, ampersands, quotes, and newline characters.
It does not HTML-encode values. The caller must return or display the result as plain text, for example with `text/plain; charset=UTF-8`.
Do not embed the result in an HTML document and assume it is safe.
### 4.2 HTML rendering
Use `renderHtml(template, context)` when the intended output is HTML.
Static template markup is retained. Dynamic interpolations are encoded for the detected supported HTML text-node or quoted-attribute context. URL attributes also undergo URI syntax and scheme validation before attribute encoding.
Example template:
```javascript
<p>Hello ${recipientName}</p>
<a href="${targetUrl}" title="${linkTitle}">Open</a>
```
Example values:
- `recipientName`: `<script>alert(1)</script>`
- `targetUrl`: `https://example.test/account?a=1&b=2`
- `linkTitle`: `Account "details"`
The dynamic recipient value is emitted as text, attribute characters are encoded, and the URL is checked before it is written into the attribute.
### 4.3 Unsupported HTML interpolation contexts
Dynamic interpolation is rejected in unsupported positions, including:
- Unquoted attributes
- Script and style content
- HTML comments
- Unsupported tag or markup positions
Do not interpolate untrusted values into JavaScript, CSS, event-handler attributes, SVG, or raw HTML.
Unsafe URL schemes are rejected rather than rewritten. A conditional branch does not make an otherwise unsupported interpolation safe.
### 4.4 Encoding is not sanitization
HTML rendering encodes dynamic values for supported contexts; it does not sanitize template markup.
Static markup is preserved, including potentially dangerous elements or attributes. Template source must therefore be trusted, reviewed, and protected from untrusted modification.
The renderer is not a general-purpose HTML sanitizer and does not provide a user-authored rich-HTML allowlist.
If an application accepts user-authored rich HTML, it needs a separately selected and vetted sanitizer with an explicit allowlist before that markup is trusted.
If rendering fails, treat the whole operation as failed. Do not publish partial output.
## 5. Template composition
The renderer supports `${...}` and `#{...}` expressions, conditional sections, and bounded list iteration.
Conditional example:
```javascript
$$if (enabled)
Hello ${recipientName}
$$else
Not enabled
$$endif
```
Iteration example:
```javascript
$$for (var item : items)
${item}
$$endfor
```
Nested conditionals and iterations are subject to configured limits. Unsupported directives and external template includes are rejected.
## 6. RenderingContext
`RenderingContext` is an immutable, bounded input boundary for one rendering operation.
The application creates it and passes it to `ExpressionTemplateRenderer`.
### 6.1 Supported values
| Category | Supported types |
| --- | --- |
| Null | `null` |
| Boolean | `Boolean` |
| Integer numbers | `Integer`, `Long` |
| Decimal numbers | `Double`, `BigDecimal` |
| Text | `String` |
| Collections | `List<?>` containing supported values |
| Maps | `Map<?, ?>` with string keys and supported values |
Nested maps and lists are recursively validated and defensively copied.
Arbitrary application objects, custom domain objects, service objects, persistence entities, and unsupported collection types are rejected with `IllegalArgumentException`.
Example:
```javascript
Map<String, Object> values = Map.of(
  "tenantId", "tenant-1",
  "principal", "user-1",
  "scope", "notification"
);

RenderingContext context = new RenderingContext(values);
```
The context also supports an explicit `ResourceControlConfig`:
```javascript
RenderingContext context =
  new RenderingContext(values, resourceControlConfig);
```
The one-argument constructor uses `ResourceControlConfig.DEFAULT`.
### 6.2 Defensive copying and immutability
At construction, the context copies the top-level map and recursively copies supported nested maps and lists.
Those maps and lists are exposed as unmodifiable collections. The `values()` method returns the unmodifiable context map.
Changes to the caller's original collections after construction do not change the context snapshot. Callers cannot mutate the snapshot through `values()`.
### 6.3 Input limits
The context applies configured limits to:
- Top-level variable count
- String and key length
- Collection entries
- Nesting depth
If an input exceeds a configured limit, context construction fails with `IllegalArgumentException`.
### 6.4 Nested data and expression access
The fact that nested maps and lists can be supplied as input data does not mean general map/list introspection or arbitrary nested property navigation is enabled in JEXL.
Expression access remains governed by the restricted engine and sandbox policy. Do not assume arbitrary method calls or collection introspection are supported.
## 7. Tenant and request context isolation
Create a separate `RenderingContext` for each rendering operation.
Compiled expression structures may be reused, but request-specific evaluation values must remain separate.
The implementation and regression tests demonstrate in-process isolation of rendering inputs and evaluation state, including concurrent rendering with independent contexts. This is not a complete multi-tenant security system.
The host application remains responsible for:
- Authenticating the incoming request.
- Resolving tenant and principal from trusted server-side information.
- Performing authorization checks.
- Loading only data the principal is permitted to access.
- Preparing permitted values and creating the operation-specific `RenderingContext`.
- Keeping tenant-specific request data out of shared mutable state.
- Applying equivalent isolation to repositories, caches, background tasks, and other application services.
Do not trust a tenant identifier supplied by an untrusted client without validating it against the authenticated principal's permissions.
The rendering component does not perform authentication, authorization, tenant discovery, or tenant-aware data access. It does not automatically propagate tenant context across services or application instances.
## 8. Spring Boot integration
The repository includes an optional Spring configuration adapter in:
`org.xplore.bluesky.poc.jexl.spring`
The adapter consists of:
- `JexlResourceProperties`, which binds settings under the `jexl.resource` prefix.
- `JexlSpringConfiguration`, which registers the `ResourceControlConfig`, restricted `JexlEngine`, `ExpressionCompiler`, and `ExpressionTemplateRenderer` beans.
The renderer bean declares `close` as its destruction method so its owned execution resources are closed with the Spring context.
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
The host application must supply its own application entry point and component configuration.
The repository is not a complete Spring Boot application and does not provide an auto-configuring starter.
The `application.yml` in this repository is a property example. Copy the relevant `jexl.resource` settings into the host application's configuration.
The host application remains responsible for authentication, authorization, tenant resolution, data access, template governance, and transport of rendered output.
Do not register request-specific `RenderingContext` values as singleton state.
See the [Configuration Guide](CONFIGURATION-GUIDE.md) for the property reference and defaults.
## 9. Security and operational limitations
- The engine uses `JexlPermissions.NONE` and `JexlSandbox(false)` as a deny-by-default starting profile and defense-in-depth measure. This is not a certified or complete JVM sandbox.
- Execution deadlines and interruption provide best-effort in-process cancellation. Java interruption cannot forcibly terminate arbitrary non-cooperative computation.
- In-process resource limits are not hard operating-system CPU or memory quotas.
- Context isolation does not replace authentication, authorization, tenant-aware data access, or sandboxing.
- URL scheme validation is not a host allowlist or a complete destination-trust policy.
- Static HTML template markup is trusted input; output encoding is not HTML sanitization.
- Do not use this experimental project as a security boundary for hostile expressions or untrusted multi-tenant workloads without a separately designed and validated isolation boundary.
No production adoption is authorized by this demo. 
## 10. Related user documentation
- [Installation and Setup](INSTALLATION-AND-SETUP.md)
- [Configuration Guide](CONFIGURATION-GUIDE.md)
- [Troubleshooting](TROUBLESHOOTING.md)
- [Demo Guide](../DEMO-GUIDE.md)
- [Project README](../../README.md)