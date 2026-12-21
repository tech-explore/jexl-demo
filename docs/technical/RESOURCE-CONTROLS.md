# JEXL Resource Controls — Technical Reference

- **Documentation story:** JEXL-DOC-001.6 — Technical Documentation
- **Project version inspected:** `0.8.0`
- **Implementation baseline:** Java 21; Apache Commons JEXL 3.7.1; Spring Boot 4.1.3
- **Status:** Current implementation reference

## 1. Purpose and authority

This document records the resource-control properties, enforcement points, operational semantics and verification references implemented in the repository. It supersedes the earlier JEXL-002 configuration-design description as the current implementation reference; the original task and acceptance records remain historical evidence.

The end-to-end rendering lifecycle and its architectural rationale are documented in [the architecture execution model](../architecture/EXECUTION-MODEL.md). This document focuses on the concrete configuration and implementation contract. It does not define production capacity recommendations or hard isolation guarantees.

## 2. Configuration source

Spring Boot binds properties under `jexl.resource` through `JexlResourceProperties`. The adapter converts the bound values into the immutable `ResourceControlConfig` record. The record rejects non-positive numeric limits and a null, zero or negative execution timeout.

The checked-in defaults are in [`application.yml`](../../src/main/resources/application.yml). The Java defaults are also declared by `JexlResourceProperties` and `ResourceControlConfig.DEFAULT`; keep these values aligned when changing the baseline.

| YAML property | Default | Enforcement boundary | Measurement / scope |
|---|---:|---|---|
| `max-expression-length` | `4096` | `ExpressionCompiler` | Java `String.length()` per embedded expression, not the complete static template |
| `max-context-variables` | `50` | `RenderingContext` | Number of top-level variables |
| `max-context-string-length` | `4096` | `RenderingContext` | Each accepted string value, top-level variable name and nested map key; Java `String.length()` |
| `max-context-nesting-depth` | `8` | `RenderingContext` | Recursive map/list nesting beneath the top-level context |
| `max-collection-entries` | `100` | `RenderingContext` | Entries in each individual map or list; not an aggregate across all collections |
| `max-expression-nesting-depth` | `16` | `ExpressionComplexityValidator` | Maximum lexical delimiter nesting |
| `max-expression-tokens` | `256` | `ExpressionComplexityValidator` | Tokens counted by the conservative lexical scanner |
| `max-expression-operators` | `64` | `ExpressionComplexityValidator` | Operator groups counted by the conservative lexical scanner |
| `max-rendered-output-length` | `16384` | `ExpressionTemplateRenderer.BoundedOutputWriter` | Cumulative Java string length of rendered output |
| `execution-timeout` | `250ms` | `BoundedExpressionExecutor` | Caller wait deadline for the complete render execution task |
| `max-concurrent-evaluations` | `4` | `BoundedExpressionExecutor` | Maximum admitted in-flight operations per renderer executor |
| `max-template-iterations` | `1000` | `ExpressionTemplateRenderer` | Cumulative loop-item count per render operation |

The values are the checked-in PoC defaults. They are not certified production limits and should not be interpreted as a capacity recommendation for a particular deployment.

## 3. Enforcement details

### 3.1 Expression input and complexity

`ExpressionCompiler` applies the expression-length check and then invokes `ExpressionComplexityValidator` before JEXL parsing/compilation. The complexity validator counts lexical tokens, operator groups and delimiter depth while excluding operator-like characters inside quoted string literals. JEXL parser validation remains a separate step.

The complexity validator is a conservative lexical guard. It is not an abstract-syntax-tree cost model, runtime operation counter, CPU estimator or proof that an expression is inexpensive. The configured expression-length limit applies to each embedded expression. Static template text outside expressions is not subject to that same length check.

### 3.2 Rendering context

`RenderingContext` validates the top-level variable count and recursively copies supported values. Supported values are `null`, `Boolean`, `Integer`, `Long`, `Double`, `BigDecimal`, `String`, lists of supported values and maps with string keys and supported values. Nested maps and lists are exposed as immutable copies. Unsupported application objects and non-string map keys are rejected.

String limits apply independently to values and keys. Collection-entry limits apply to each map or list independently. These checks occur while constructing the context; they do not cap memory already allocated by the caller before construction, nor do they impose an aggregate element or byte budget across the complete context.

### 3.3 Rendered output and template loops

The renderer creates one bounded writer for each render operation. The writer checks cumulative output length before appending. The unit is Java string length, not encoded byte length or Unicode code-point count. The output limit does not prevent an expression from creating a large intermediate object or string before the writer receives it.

The iteration counter is shared across the render operation. Each loop item increments the same counter, including items processed by nested or subsequent loops. Exceeding the configured maximum raises `TemplateIterationLimitException`.

### 3.4 Execution admission and timeout

Each `ExpressionTemplateRenderer` owns one `BoundedExpressionExecutor`. Its semaphore admits no more than `maxConcurrentEvaluations` in-flight render operations. The executor also has a fixed-size worker pool and a bounded internal hand-off queue; the queue does not provide additional admission capacity beyond the semaphore limit.

The configured timeout is applied to the complete render execution task, including its embedded evaluations and iteration. Template pre-validation and parsing happen before submission and are outside this executor wait deadline.

When the caller deadline expires, the executor requests cancellation with interruption and returns `ExpressionExecutionTimeoutException` to the caller. A cooperative task can stop and release its permit. A task that ignores interruption can continue running and retains its worker/admission permit until it actually exits. Capacity can therefore remain unavailable after the caller has received a timeout. New submissions are rejected with `ExpressionExecutionRejectedException` while no permit is available.

The concurrency limit is per renderer/executor instance, not JVM-wide and not tenant-wide. The Spring configuration supplies a singleton renderer bean, but manually creating additional renderer instances creates additional executors and independent limits.

Closing the renderer calls `shutdownNow()` on its executor. Interruption remains a request; shutdown cannot forcibly terminate non-cooperative computation.

## 4. Failure mapping

| Condition | Observable failure |
|---|---|
| Invalid resource-control configuration | `IllegalArgumentException` during configuration construction/startup |
| Expression length or complexity limit | `ExpressionValidationException` with the corresponding validation code |
| Invalid JEXL syntax | `ExpressionValidationException` with syntax validation code |
| Unsupported context value or exceeded context limit | `IllegalArgumentException` during `RenderingContext` construction |
| Template iteration limit exceeded | `TemplateIterationLimitException` |
| Rendered output limit exceeded | `RenderedOutputLimitException` |
| Executor capacity unavailable | `ExpressionExecutionRejectedException` |
| Whole-render caller deadline expires or caller is interrupted | `ExpressionExecutionTimeoutException` |

A timeout response is not evidence that the underlying computation has terminated. Callers must not treat it as proof of resource reclamation.

## 5. Source and test references

Implementation:

- [`ResourceControlConfig`](../../src/main/java/org/xplore/bluesky/poc/jexl/resource/ResourceControlConfig.java)
- [`ExpressionComplexityValidator`](../../src/main/java/org/xplore/bluesky/poc/jexl/resource/ExpressionComplexityValidator.java)
- [`BoundedExpressionExecutor`](../../src/main/java/org/xplore/bluesky/poc/jexl/resource/BoundedExpressionExecutor.java)
- [`JexlResourceProperties`](../../src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlResourceProperties.java)
- [`JexlSpringConfiguration`](../../src/main/java/org/xplore/bluesky/poc/jexl/spring/JexlSpringConfiguration.java)
- [`ExpressionTemplateRenderer`](../../src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java)

Regression coverage:

- `ResourceControlConfigTest`
- `ResourceInputLimitsTest`
- `ExpressionComplexityValidatorTest`
- `BoundedExpressionExecutorTest`
- `BoundedExpressionExecutorConcurrencyTest`
- `ResourceExhaustionRecoveryTest`
- `JexlSpringConfigurationTest`
- `JexlSpringResourcePressureTest`

Run the repository test suite with `mvn clean test` in an environment with Maven and the project dependencies available. This documentation preparation environment did not have Maven installed, so no fresh Maven result is claimed here.

## 6. Explicit limitations

The implementation provides bounded accepted context structures, lexical expression guards, bounded output accumulation, bounded in-flight render admission and a caller wait deadline. It does not provide a hard real-time deadline, forced termination of arbitrary Java computation, hard per-render CPU/heap limits, process isolation, or guaranteed reclamation from non-cooperative work.

If the threat model requires hard CPU/memory containment or guaranteed termination, execution must be moved behind a separately supervised process boundary with operating-system-enforced limits and a kill/restart policy. Such process isolation is not implemented by this project.

## 7. Related documentation

- [Architecture execution model](../architecture/EXECUTION-MODEL.md)
- [Architecture component design](../architecture/COMPONENT-DESIGN.md)
- [Security architecture](../architecture/SECURITY-ARCHITECTURE.md)
- [Historical JEXL-002 execution-safety report](../EXECUTION-SAFETY-REPORT.md)
