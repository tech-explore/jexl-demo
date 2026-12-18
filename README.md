# Standalone JEXL Expression Demo
**Version:** 1.0.0
**Status:** Version 1.0.0 — not production-certified
**Purpose:** A domain-neutral demonstration of Apache Commons JEXL 3.7.1, providing restricted expression evaluation and controlled template rendering with resource controls.
JEXL Demo is a reusable, in-process expression-rendering subsystem with a standalone console application and an optional Spring configuration adapter. It demonstrates how expression evaluation and template rendering can be integrated into Java applications while retaining explicit security and resource-control boundaries.
## Requirements
- Java 21
- Apache Maven 3.9+
- Internet access on the first Maven run to resolve dependencies
## Logging
The application uses SLF4J as its logging API, Apache Log4j2 as its sole logging backend, and Lombok `@Slf4j` for logger-field generation.
The default configuration is `src/main/resources/log4j2.xml` and writes operational logs to the console. The application logs lifecycle and resource-control outcomes without logging expression source, rendering-context values, or rendered output.
See `docs/LOGGING.md` for logging conventions and sensitive-data restrictions.
## Build and run
Run the complete test suite:
```javascript
mvn clean test
```
Run the console demonstration:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```
Start the interactive expression prompt:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```
### Interactive prompt
The interactive prompt exposes a predefined catalogue of simple values rather than arbitrary Java application objects.
Example expressions:
```javascript
unitPrice * quantity
temperature >= lowerLimit && temperature <= upperLimit
score >= passMark ? 'PASS' : 'REVIEW'
region == 'EU' && currency == 'EUR'
```
Available commands:
| Command | Purpose |
| --- | --- |
| `:help` | Show available commands and expression guidance |
| `:vars` | Show predefined variables and values |
| `:examples` | Show predefined expressions |
| `:q` or `:quit` | Exit the prompt |
## Core capabilities
- Restricted Apache Commons JEXL expression evaluation.
- Immutable and validated rendering input through `RenderingContext`.
- Template rendering for static text, expression interpolation, conditional sections, and bounded list iteration.
- Expression validation, compilation, and bounded compiled-expression caching.
- Configurable input, expression-complexity, iteration, output, concurrency, and execution-wait limits.
- Plain-text rendering and a constrained HTML rendering path with context-sensitive encoding of supported dynamic values.
- Optional Spring integration for configuration-property binding and dependency-injected engine, compiler, and renderer beans.
- Automated functional, security-regression, concurrency, resource-control, and integration tests.
## Project structure
| Component | Responsibility |
| --- | --- |
| `RestrictedJexlEngine` | Central restricted JEXL engine configuration |
| `RenderingContext` | Immutable input boundary that validates accepted values and rejects arbitrary Java objects |
| `ExpressionCompiler` | Expression validation, compilation, and bounded cache management |
| `ExpressionTemplateRenderer` | Controlled template rendering and output handling |
| `JexlExpressionDemo` | Standalone console demonstration |
| `JexlSpringConfiguration` | Optional Spring integration configuration |
| `src/test` | Automated functional and security regression tests |
| `docs` | User, architecture, security, and technical documentation |
## Spring Boot integration
The project provides an optional Spring configuration adapter in `org.xplore.bluesky.poc.jexl.spring`.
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
The configuration registers the resource properties, resource-control configuration, restricted JEXL engine, expression compiler, and template renderer.
The renderer owns its bounded execution resources and must be closed during application shutdown. The supplied Spring configuration provides the corresponding bean lifecycle integration.
This repository provides an integration adapter, not a complete Spring Boot application or auto-configuration starter.
The host application remains responsible for authentication, authorization, tenant resolution, data access, template governance, and transport of rendered output.
## Security and limitations
The JEXL engine combines `JexlPermissions.NONE` with `JexlSandbox(false)`. This is a deny-by-default starting profile and a defense-in-depth measure; it is not proof of a complete JVM sandbox.
The rendering context validates accepted input types and prevents arbitrary application objects from being exposed to expressions.
Execution deadlines and interruption provide best-effort in-process cancellation. Java interruption cannot forcibly terminate arbitrary non-cooperative computation. In-process resource controls do not provide hard CPU or memory isolation.
HTML output encoding is context-sensitive for supported rendering locations. It is not a general-purpose HTML sanitizer. Static HTML template markup remains trusted input.
Do not treat this proof of concept as suitable for hostile expressions or multi-tenant production workloads without a separately designed and validated isolation boundary.
This proof of concept does not authorize production adoption. Any production use requires a separate security assessment, a validated isolation boundary, and explicit approval by the adopting application owner.

## General usage examples

The following guides provide practical examples of expression evaluation, template rendering, rendering-context construction, and in-process context isolation.

| Example | Description |
| --- | --- |
| [01 — Expression Evaluation](docs/examples/general-usage/01-expression-evaluation.md) | Evaluate restricted JEXL expressions using scalar input values |
| [02 — Template Rendering](docs/examples/general-usage/02-template-rendering.md) | Render dynamic values, conditional sections, collections, plain text, and constrained HTML |
| [03 — RenderingContext](docs/examples/general-usage/03-rendering-context.md) | Construct validated immutable rendering-context snapshots |
| [04 — Tenant Context Isolation](docs/examples/general-usage/04-tenant-context-isolation.md) | Understand sequential and concurrent in-process rendering-context separation |

The examples are supported by executable JUnit tests under `src/test/java/org/xplore/bluesky/poc/jexl/examples/`. Run them individually with Maven or run the complete suite using `mvn clean test`.

These examples demonstrate the capabilities and boundaries of this proof of concept. In particular, rendering-context isolation does not provide tenant authentication, authorization, or distributed tenant isolation.

## Notification rendering examples

The following examples demonstrate how JEXL-Demo can render notification content. They cover content preparation only; JEXL-Demo does not deliver notifications.

| Example | Description |
| --- | --- |
| [Email notification rendering](docs/examples/email/README.md) | Render email subjects, plain-text bodies and HTML bodies |
| [SMS notification rendering](docs/examples/sms/README.md) | Render concise plain-text SMS content |
| [In-app notification rendering](docs/examples/in-app-notifications/README.md) | Render notification titles and messages |

The host application remains responsible for notification recipients, authorization, preferences, persistence, delivery, provider integration and delivery status.

## Project documentation
| Document | Description |
| --- | --- |
| [User Manual](docs/USER-MANUAL.md) | User-oriented walkthrough and usage guidance |
| [Demo Guide](docs/DEMO-GUIDE.md) | Demonstration scenarios and examples |
| [Architecture Overview](docs/architecture/ARCHITECTURE-OVERVIEW.md) | Architecture and component boundaries |
| [Component Design](docs/architecture/COMPONENT-DESIGN.md) | Component responsibilities, dependencies, and lifecycle |
| [Execution Model](docs/architecture/EXECUTION-MODEL.md) | Rendering execution, concurrency, deadlines, and cancellation |
| [Security Architecture](docs/architecture/SECURITY-ARCHITECTURE.md) | Security boundaries, responsibilities, and residual risks |
| [Resource Controls](docs/technical/RESOURCE-CONTROLS.md) | Enforced resource limits and their semantics |
| [Tenant Isolation](docs/technical/TENANT-ISOLATION.md) | Rendering-context and tenant-isolation boundaries |
| [Output Safety](docs/technical/OUTPUT-SAFETY.md) | Plain-text and HTML output behavior and limitations |
| [Logging](docs/technical/LOGGING.md) | Logging implementation and sensitive-data restrictions |
| [Expression Language Glossary](docs/EXPRESSION-LANGUAGE-GLOSSARY.md) | Terminology used by the project |
| [Release Notes](RELEASE-NOTES.md) | Project release history |