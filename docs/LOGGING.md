# Logging Architecture and Conventions

## 1. Components

- **SLF4J 2.0.17:** application logging API.
- **Apache Log4j2 2.25.3:** sole logging backend through `log4j-slf4j2-impl`.
- **Lombok 1.18.42:** compile-time generation of the `log` field through `@Slf4j`.
- **Configuration:** `src/main/resources/log4j2.xml`.

Do not add Logback, `slf4j-simple`, `log4j-to-slf4j`, or another SLF4J provider alongside the configured Log4j2 provider.

## 2. Logging levels

| Level | Usage |
|---|---|
| ERROR | Unexpected failures requiring operator attention; avoid duplicating the same failure at multiple layers |
| WARN | Validation rejection, timeout, cancellation request, and worker-capacity exhaustion |
| INFO | Application lifecycle and significant operational milestones |
| DEBUG | Evaluation lifecycle and safe diagnostic metadata |
| TRACE | Disabled by default; only narrowly scoped diagnostics without sensitive payloads |

## 3. Permitted diagnostic fields

Where applicable, log an opaque evaluation/correlation identifier, event outcome, elapsed time, configured deadline, input/output lengths, worker capacity, cancellation-request result, and sanitized failure category. Use parameterized SLF4J messages.

## 4. Prohibited log content

Never log expression source, template content, rendering-context values, rendered output, credentials, tokens, secrets, or unfiltered provider/exception payloads. Do not log exception messages from expression evaluation because they may contain source fragments or data values. Prefer exception class/category only after review.

## 5. Behavioural requirements

Logging is observational and must not alter expression evaluation, timeout/cancellation, admission, or recovery outcomes. Avoid logging in tight per-token or per-character loops. Do not add logging callbacks that can execute user-supplied code.

## 6. Configuration

The default `log4j2.xml` writes to standard output using timestamp, level, thread, abbreviated logger name, and message. The project package logger defaults to INFO; root logging defaults to WARN. Configuration changes should retain the sensitive-data restrictions above.

## 7. Verification

Run `mvn clean test`. `LoggingFoundationTest` verifies that Log4j2 is the active SLF4J provider and that the configuration is available at runtime. Review sample logs from normal, rejected, timed-out, and failed evaluations to confirm that prohibited payloads are absent.
