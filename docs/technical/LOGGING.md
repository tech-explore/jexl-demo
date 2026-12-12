# Logging — Technical Reference

- **Documentation story:** JEXL-DOC-001.6 — Technical Documentation
- **Project version inspected:** `0.8.0`
- **Status:** Current logging implementation reference

## 1. Logging stack

The project uses the following logging components:

| Component | Version | Role |
|---|---:|---|
| SLF4J API | `2.0.17` | Application logging facade |
| Apache Log4j2 | `2.25.3` | Logging implementation and backend |
| Lombok | `1.18.42` | Generates the `log` field for classes annotated with `@Slf4j` |

The configured SLF4J provider is `log4j-slf4j2-impl`. Do not add Logback, `slf4j-simple`, `log4j-to-slf4j` or another competing SLF4J provider.

The runtime configuration is [`src/main/resources/log4j2.xml`](../../src/main/resources/log4j2.xml). Dependency versions are declared in [`pom.xml`](../../pom.xml).

## 2. Active configuration

The checked-in Log4j2 configuration:

- writes to the console appender targeting standard output;
- formats timestamp, level, thread name, abbreviated logger name and message;
- sets the `org.xplore.bluesky.poc` package logger to `INFO`; and
- sets the root logger to `WARN`.

The package logger's `INFO` threshold means the current `DEBUG` call sites are suppressed by the default configuration. `WARN` events from the project package are emitted. The configuration does not define a file appender, rolling-file policy, asynchronous appender, JSON layout or MDC/correlation-field layout.

## 3. Current application log events

The following describes log calls present in the inspected production source. It distinguishes implemented events from general logging conventions.

| Component | Level | Event and fields |
|---|---|---|
| `ExpressionTemplateRenderer` | DEBUG | Render accepted: evaluation ID, template length and context-variable count |
| `ExpressionTemplateRenderer` | DEBUG | Render completed: evaluation ID, duration in milliseconds and output length |
| `ExpressionTemplateRenderer` | DEBUG | Renderer close requested |
| `BoundedExpressionExecutor` | WARN | Admission rejected: active worker count and queued-task count |
| `BoundedExpressionExecutor` | WARN | Executor-level rejection: active worker count and queued-task count |
| `BoundedExpressionExecutor` | WARN | Caller deadline exceeded: whether cancellation was requested |
| `BoundedExpressionExecutor` | WARN | Caller interrupted: whether cancellation was requested |
| `BoundedExpressionExecutor` | WARN | Worker failure: cause class name, not the exception message |
| `BoundedExpressionExecutor` | DEBUG | Executor shutdown: active worker count and queued-task count |

The inspected production call sites use `DEBUG` and `WARN`. No `INFO`, `ERROR` or `TRACE` calls were found in the inspected main-source logging call sites. Logging-level descriptions in older planning documents should not be mistaken for implemented event coverage.

## 4. Sensitive-data restrictions

Do not log:

- expression source or template content;
- rendering-context values or tenant/principal data;
- rendered output;
- credentials, access tokens, secrets or keys; or
- unreviewed exception messages or provider payloads that may contain expression fragments or user data.

Use parameterized logging and safe diagnostic metadata. Do not add logging inside per-token or per-character processing loops, and do not allow logging callbacks to execute user-supplied code.

The current source call sites log lengths, counts, elapsed time, capacity information, cancellation outcomes and a failure class name rather than expression/template/context/output contents. This is a source-inspection finding, not a comprehensive automated log-redaction guarantee.

## 5. Verification

`LoggingFoundationTest` contains two checks:

- `log4j2IsTheActiveSlf4jProvider` verifies that the active `ILoggerFactory` is `org.apache.logging.slf4j.Log4jLoggerFactory`;
- `log4j2ConfigurationIsOnTheRuntimeClasspath` verifies that `log4j2.xml` is available on the test runtime classpath.

These tests verify provider selection and configuration discovery. They do not verify every log event, level threshold, payload-redaction rule or operational log sample. Review normal, rejected, timed-out and failed execution logs when changing logging behavior.

Run `mvn clean test` in an environment with Maven and project dependencies available. Maven was not installed in the documentation preparation environment; no fresh Maven test-suite pass is claimed here.

## 6. Change controls

When changing the logging backend or configuration:

1. Keep one SLF4J provider on the runtime classpath.
2. Preserve the sensitive-data restrictions in Section 4.
3. Review the effective package and root thresholds against the intended operational visibility.
4. Add or update tests for any new provider/configuration contract.
5. Inspect representative logs to ensure that diagnostics do not expose expression, template, context or output content.

## 7. Related documentation

- [Architecture Component Design](../architecture/COMPONENT-DESIGN.md)
- [Security Architecture](../architecture/SECURITY-ARCHITECTURE.md)
- [Resource Controls](RESOURCE-CONTROLS.md)
- [Logging foundation test](../../src/test/java/org/xplore/bluesky/poc/logging/LoggingFoundationTest.java)
