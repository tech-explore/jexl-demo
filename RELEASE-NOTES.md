# JEXL Demo — Release Notes
JEXL Demo is a Java expression-evaluation and template-rendering component built around Apache Commons JEXL. It provides restricted expression evaluation, controlled template composition, configurable resource controls, and optional Spring integration.
## Current Project Baseline
| Item | Version |
| --- | --- |
| Maven project version | 1.0.0 |
| Java | 21 |
| Apache Commons JEXL | 3.7.1 |
| Spring Boot integration | 4.1.3 |
| Build system | Maven |
| Logging | SLF4J with Log4j2 |
## Capabilities
### Restricted Expression Evaluation
- Centralized JEXL engine configuration.
- Deny-by-default permissions using restrictive JEXL permissions and sandbox configuration.
- Strict expression evaluation with silent evaluation disabled.
- Restrictions on reflection, class resolution, object construction, static access, namespaces, and unrestricted object or property access.
- A defined set of supported expression operations.
### Validated Rendering Context
- Immutable rendering contexts built from caller-supplied values.
- Defensive copying of supported nested maps and lists.
- Support for scalar values including strings, booleans, numeric values, and null.
- Recursive validation of nested collection values.
- Rejection of arbitrary application objects and non-string map keys.
- Configurable limits on context variable count, string length, nesting depth, and collection size.
### Expression Compilation and Caching
- Separate expression validation and compilation through a reusable compiler component.
- Expression complexity checks before compilation.
- Reusable compiled JEXL expressions.
- Bounded, access-ordered LRU cache with a default capacity of 256 expressions.
- Configurable cache capacity, including the option to disable caching.
- Cache statistics for size, capacity, compilation count, and cache hits.
- Consistent compilation and validation behavior across template rendering.
### Template Rendering
- Composition of static text and dynamic expression values.
- `${...}` and `#{...}` expression interpolation.
- Conditional sections using `$$if`, `$$else`, and `$$endif`.
- Bounded list iteration using `$$for` and `$$endfor`.
- Scoped rendering contexts for iteration variables.
- Deterministic processing of the supported template directive subset.
Unsupported script directives and external template includes are not part of the current renderer contract.
### Resource and Execution Controls
- Configurable expression source-length limits.
- Expression nesting, token-count, and operator-count limits.
- Context size, nesting, and collection-entry limits.
- Configurable maximum rendered-output length.
- Configurable maximum template iterations.
- Bounded concurrent expression evaluation.
- Configurable execution deadlines.
- Controlled rejection when execution capacity is unavailable.
- Controlled timeout and cancellation handling.
- Executor lifecycle and recovery safeguards.
The default resource configuration is an engineering starting profile and should be reviewed against the workload of the integrating application.
### Output Handling
- Plain-text template rendering.
- HTML rendering with context-sensitive encoding of supported dynamic values.
- HTML text-node and quoted-attribute encoding.
- URL-attribute validation with restrictions on permitted URL schemes.
- Rejection of unsupported dynamic contexts, including script/style content, HTML comments, event-handler attributes, and style attributes.
- Configurable rendered-output size limits.
Static HTML template markup is trusted input. The HTML rendering functionality is not a general-purpose HTML sanitizer.
### Spring Integration
- Optional Spring integration adapter.
- Resource configuration binding through `jexl.resource` properties.
- Dependency-injected beans for resource configuration, restricted JEXL engine, expression compiler, and template renderer.
- Managed renderer lifecycle and executor cleanup through Spring bean destruction.
The project supplies an integration adapter, not a complete Spring Boot application.
### Logging and Diagnostics
- SLF4J as the logging API with Log4j2 as the logging implementation.
- Configured console logging with timestamps, severity levels, thread names, and logger names.
- Operational diagnostics for execution admission, rejection, timeout, cancellation requests, rendering completion, and validation or output-limit failures.
- Restrictions on logging expression source, context values, rendered content, credentials, and other sensitive input data.
## Security and Usage Considerations
- The restrictive JEXL configuration is a defense-in-depth measure, not a certified or complete JVM sandbox.
- The rendering context accepts only explicitly supported values. Integrating applications should avoid exposing unrestricted application objects to expression evaluation.
- Per-render context isolation and defensive snapshots help prevent accidental state sharing. They do not provide tenant resolution, authentication, authorization, or enforcement of tenant access policies.
- Execution deadlines and interruption provide best-effort cancellation. Non-cooperative computation may continue after a caller timeout.
- Bounded concurrency and input/output limits do not establish hard CPU or memory quotas.
- Hostile or non-cooperative workloads require a separately designed and validated process or container isolation boundary with operating-system resource limits and supervised termination.
- Static HTML template markup must be trusted and governed by the integrating application.
- The host application remains responsible for authentication, authorization, tenant resolution, data access, template governance, and delivery of rendered output.
- This experimental proof of concept is not production-certified and does not by itself authorize production adoption.
## Compatibility and Versioning
The Maven project version identifies the current project baseline. Documentation changes and internal development increments do not constitute separate Maven releases.
Compatibility-sensitive changes should be recorded here when they affect public APIs, expression behavior, template syntax, configuration, or supported runtime environments.
New release entries should be appended chronologically and describe user-visible functionality, compatibility changes, and relevant security implications.

## Automated Test Coverage
The project includes automated functional, security-regression, resource-control, concurrency, and integration tests.
The test suite covers:
- Expression evaluation, including arithmetic, comparisons, boolean logic, conditional expressions, and string operations.
- Restricted expression access, including reflection, class resolution, construction, static access, namespaces, object/property access, and collection access.
- Rendering-context validation, defensive copying, immutability, and rejection of unsupported application objects.
- Expression validation, compilation, caching, and compiler integration with template rendering.
- Template interpolation, conditional sections, bounded iteration, and output limits.
- Plain-text rendering and HTML output encoding for supported contexts.
- Input, expression-complexity, iteration, and rendered-output limits.
- Concurrent execution, admission control, rejection, timeout, cancellation, and executor recovery.
- Concurrent rendering and per-render context isolation.
- Spring configuration, bean lifecycle, and resource-pressure behavior.
- Logging configuration and operational logging behavior.
- Benchmark workload execution and report validation.
These tests provide regression coverage for the implemented functionality. Passing a finite test suite does not constitute complete security certification, exhaustive validation of all possible expressions, or proof of production suitability.
## Performance and Scalability Validation
The project includes benchmark and integration-load harnesses for evaluating expression compilation, cache behavior, context size, expression complexity, template rendering, concurrency, and resource behavior.
The available integration-load evidence includes:
- Single-thread and concurrent rendering workloads.
- Caller concurrency levels of 1, 2, 4, and 8.
- Static text, warm and cold expression interpolation, conditional rendering, iteration, and HTML interpolation workloads.
- Separate warm-up and measurement phases.
- Mean latency, p95 latency, and throughput measurements.
- Sustained-load, burst, saturation, and recovery phases.
- Operation outcome accounting and JVM resource sampling.
Recorded finite test runs demonstrate successful workload execution, expected rejection under burst and saturation conditions, and recovery after load subsides.
### Performance Guarantees and Limitations
Performance measurements are observations from specific test environments and workloads. They are not universal performance guarantees or contractual service-level objectives.
The current project does not establish:
- Guaranteed throughput or maximum request rate.
- Guaranteed mean, p95, or p99 latency.
- Maximum supported production concurrency.
- Long-duration production scalability or stability.
- Hard CPU, heap, or native-memory limits per expression.
- Guaranteed termination of non-cooperative expressions after a timeout.
Concurrency and resource controls provide bounded admission and best-effort execution management. They do not replace process-level isolation or operating-system resource controls.
Performance results should be interpreted with their workload, cache mode, concurrency level, JVM configuration, hardware, and measurement limitations. Numerical performance targets should only be published after repeatable, comparable baseline measurements and explicit acceptance of the resulting thresholds.

## JEXL-Demo 1.0.0
**Release type:** Initial versioned release
**Project version:** 1.0.0
**Java baseline:** 21
**Apache Commons JEXL:** 3.7.1
**Spring Boot dependency management:** 4.1.3
**Build system:** Maven
### Release summary
JEXL-Demo 1.0.0 establishes the first versioned release baseline for the restricted expression evaluation and template-rendering component.
The release consolidates the implemented expression engine, rendering API, resource controls, optional Spring integration, executable examples, and developer documentation.
### Included capabilities
- Restricted Apache Commons JEXL expression evaluation using a deny-by-default configuration.
- Validated and immutable rendering contexts with defensive copying.
- Expression validation, compilation, and bounded expression caching.
- Template interpolation, conditional sections, and bounded iteration.
- Plain-text rendering and constrained HTML rendering with context-sensitive encoding.
- Configurable input, expression-complexity, output, iteration, concurrency, and execution-wait limits.
- Optional Spring configuration integration with managed renderer lifecycle.
- SLF4J logging API with Log4j2 implementation.
- Functional, security-regression, concurrency, resource-control, and Spring integration tests.
- Benchmark and integration-load test infrastructure.
- Executable email, SMS, and in-app notification rendering examples.
- User, architecture, technical, developer, and testing documentation.
### Compatibility and dependencies
- Java 21 is the supported Java baseline.
- Apache Commons JEXL remains at 3.7.1.
- Spring Boot dependency management remains at 4.1.3.
- Maven remains the supported build system.
- The standalone notification rendering examples use JEXL-Demo 1.0.0.
No dependency upgrade or separate expression-language syntax change is introduced solely by this release-version alignment.
### Security and operational limitations
- The restricted JEXL configuration is a defense-in-depth measure, not a complete or certified JVM sandbox.
- In-process execution limits do not provide hard operating-system CPU or memory isolation.
- Execution interruption cannot guarantee termination of non-cooperative computation.
- HTML output encoding is not a general-purpose HTML sanitizer.
- Authentication, authorization, tenant resolution, data access, template governance, and notification delivery remain responsibilities of the integrating application.
JEXL-Demo 1.0.0 is not production-certified. Production adoption requires a separate security assessment, a validated isolation boundary, workload-specific validation, and explicit approval by the adopting application owner.