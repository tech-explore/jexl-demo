# JEXL-Demo — Testing Strategy
## 1. Purpose
This document describes the testing approach used to validate JEXL-Demo.
The strategy covers functional correctness, expression security, rendering safety, tenant-context separation, concurrency, resource controls, lifecycle behavior, integration, and performance measurement.
The strategy is based on the implemented test structure and the approved JEXL-007 benchmarking approach.
## 2. Testing principles
1. Correctness before performance.
2. Security restrictions must remain enabled during testing.
3. Tests must use the actual implemented APIs.
4. Resource limits must be validated at normal and boundary conditions.
5. Concurrent tests must verify independent request contexts.
6. Lifecycle tests must verify cleanup and shutdown behavior.
7. Performance tests must distinguish core JEXL execution from Spring integration overhead.
8. Test evidence must be reproducible and traceable to a source revision.
## 3. Test layers
| Layer | Purpose |
| --- | --- |
| Unit tests | Validate individual components and behavior |
| Rendering tests | Validate template rendering and output handling |
| Security tests | Validate restricted expression behavior |
| Context tests | Validate accepted input and isolation boundaries |
| Concurrency tests | Validate concurrent execution behavior |
| Lifecycle tests | Validate resource cleanup and shutdown |
| Integration tests | Validate Spring-managed infrastructure |
| Benchmark tests | Measure performance characteristics |
## 4. Functional testing
Functional tests validate:
- Expression evaluation.
- Expression compilation.
- Template rendering.
- Conditional rendering.
- Iteration.
- Rendering context creation.
- Output handling.
- Error handling.
- Configured input and output boundaries.
Representative test classes include:
```javascript
ExpressionCompilerTest
ExpressionTemplateRendererTest
ExpressionTemplateRendererCompilerIntegrationTest
RenderedOutputLimitTest
PlainTextOutputHandlingTest
```
Execute the complete suite:
```javascript
mvn clean test
```
## 5. Security testing
Security regression testing validates the restrictions enforced by the current implementation.
Areas include:
- JEXL permissions.
- Sandbox restrictions.
- Reflection restrictions.
- Static access restrictions.
- Namespace restrictions.
- Class resolution and construction.
- Object property access.
- Collection access.
- Arbitrary application-object exposure.
- HTML output encoding.
- Unsafe URL rejection.
Representative tests:
```javascript
SecurityRegressionBaselineTest
RestrictedJexlEngineTest
ReflectionRestrictionsTest
StaticAccessRestrictionsTest
NamespaceRestrictionsTest
ClassResolutionAndConstructionTest
ContextObjectExposureRestrictionsTest
ObjectPropertyAccessRestrictionsTest
CollectionAccessRestrictionsTest
HtmlOutputEncodingTest
HtmlUntrustedInputContextTest
OutputSanitizationBoundaryTest
```
Run selected security tests:
```javascript
mvn -Dtest=SecurityRegressionBaselineTest test
```
Run the complete security and functional regression suite:
```javascript
mvn clean test
```
The configured deny-by-default JEXL permissions and sandbox must not be weakened to make a test pass.
A passing security regression suite is not a certification that the engine is a complete JVM sandbox.
## 6. Tenant-context isolation testing
The isolation tests verify that shared expression infrastructure does not share request-specific evaluation values.
Scenarios include:
- Reusing compiled expressions with separate evaluation contexts.
- Concurrent rendering using independent `RenderingContext` instances.
- Reusing a renderer without mixing request-specific data.
- Independent compiler cache instances.
Representative test classes:
```javascript
TenantContextIsolationTest
TenantContextIsolationExampleTest
```
Run:
```javascript
mvn -Dtest=TenantContextIsolationTest,TenantContextIsolationExampleTest test
```
The tests establish in-process context separation only.
They do not establish:
- Authentication.
- Authorization.
- Tenant-aware database access.
- Distributed context propagation.
- Cross-service isolation.
Those remain responsibilities of the integrating application and its architecture.
## 7. Concurrency testing
Concurrency tests validate the behavior of shared infrastructure under simultaneous requests.
Relevant scenarios include:
- Multiple concurrent rendering requests.
- Independent request contexts.
- Concurrent cache access.
- Bounded execution.
- Executor capacity.
- Saturation and rejection behavior.
- Timeout and cancellation behavior.
- Recovery after resource pressure.
Representative test classes:
```javascript
ConcurrentExecutionIsolationTest
ConcurrentRenderingAcceptanceTest
ConcurrencyLifecycleAcceptanceTest
BoundedExpressionExecutorConcurrencyTest
ResourceExhaustionRecoveryTest
JexlSpringResourcePressureTest
```
Run selected tests:
```javascript
mvn -Dtest=ConcurrentExecutionIsolationTest,ConcurrentRenderingAcceptanceTest,ConcurrencyLifecycleAcceptanceTest test
```
Concurrency tests validate correctness and resource behavior. They must not be interpreted as statistically controlled performance benchmarks.
## 8. Lifecycle testing
Lifecycle tests validate:
- Resource ownership.
- Renderer shutdown.
- Repeated execution.
- Resource cleanup.
- Rejection of work after shutdown where specified.
- Absence of stuck requests in the tested scenarios.
Representative test class:
```javascript
ConcurrencyLifecycleAcceptanceTest
```
Run:
```javascript
mvn -Dtest=ConcurrencyLifecycleAcceptanceTest test
```
The tests do not establish guaranteed termination of arbitrary non-cooperative tasks. Java interruption and executor shutdown are best-effort mechanisms.
## 9. Spring integration testing
Spring integration tests validate the optional Spring configuration adapter.
They cover:
- Configuration property binding.
- Bean creation.
- Dependency injection.
- Compiler and renderer registration.
- Resource lifecycle integration.
- Spring-managed execution.
Representative test classes:
```javascript
JexlSpringConfigurationTest
JexlSpringResourcePressureTest
IntegrationHarnessFoundationTest
```
Run standard Spring tests:
```javascript
mvn -Dtest=JexlSpringConfigurationTest,JexlSpringResourcePressureTest test
```
Run the benchmark-profile integration harness tests:
```javascript
mvn -Pbenchmarks -Dtest=IntegrationHarnessFoundationTest test
```
The repository provides an integration adapter, not a complete Spring Boot application or starter.
## 10. Benchmark testing
Performance testing follows the approved JEXL-007.4 strategy.
JMH is used for JVM microbenchmarks.
The separate integration-load harness measures application-level workload behavior.
### 10.1 JMH benchmark areas
The current benchmark source includes:
```javascript
CacheBehaviorBenchmark
ContextSizeBenchmark
CoreExpressionBenchmark
EvaluationBenchmark
ExpressionComplexityBenchmark
```
The benchmarks cover compilation, cache behavior, expression evaluation, context size, and expression complexity.
Run benchmark-profile packaging:
```javascript
mvn -Pbenchmarks clean package
```
Execute the generated benchmark JAR:
```javascript
java -jar target/benchmarks.jar
```
### 10.2 Integration-load workloads
The integration harness includes:
```javascript
IntegrationHarnessFoundation
IntegrationSingleThreadWorkload
IntegrationConcurrentWorkload
IntegrationStressWorkload
```
These are separate from JMH and should be interpreted according to their respective workload designs.
### 10.3 Reproducibility requirements
Every performance run should record:
- Git commit hash.
- JDK vendor and version.
- JVM options.
- Operating system.
- CPU model and processor count.
- Available memory.
- Heap settings.
- Benchmark version.
- Workload configuration.
- Warm-up duration.
- Measurement duration.
- Repetition count.
- Output report location.
### 10.4 Performance interpretation
Compare equivalent workloads and configurations.
Where available, review:
- Average latency.
- Median latency.
- p95 and p99 latency.
- Throughput.
- Cache hits and misses.
- Compilation counts.
- Resource consumption.
- Allocation behavior.
- Rejection and timeout rates.
Do not introduce arbitrary performance thresholds.
The approved strategy requires baseline measurement and review before numerical thresholds are established.
JMH results must not be presented as HTTP load-test results.
## 11. Test reports
Standard Maven test reports are written to:
```javascript
target/surefire-reports/
```
Review both the text and XML reports.
A test run should be accepted only after checking:
- Test count.
- Failures.
- Errors.
- Skipped tests.
- Relevant failure stack traces.
- Build outcome.
Performance reports and generated workload evidence must be retained separately from ordinary Surefire reports.
## 12. Test execution matrix
| Test category | Representative test | Execution |
| --- | --- | --- |
| Full regression | All standard tests | `mvn clean test` |
| Rendering | `ExpressionTemplateRendererTest` | `mvn -Dtest=ExpressionTemplateRendererTest test` |
| Security | `SecurityRegressionBaselineTest` | `mvn -Dtest=SecurityRegressionBaselineTest test` |
| Tenant isolation | `TenantContextIsolationTest` | `mvn -Dtest=TenantContextIsolationTest test` |
| Concurrency | `ConcurrentRenderingAcceptanceTest` | `mvn -Dtest=ConcurrentRenderingAcceptanceTest test` |
| Lifecycle | `ConcurrencyLifecycleAcceptanceTest` | `mvn -Dtest=ConcurrencyLifecycleAcceptanceTest test` |
| Spring | `JexlSpringConfigurationTest` | `mvn -Dtest=JexlSpringConfigurationTest test` |
| Benchmark-profile tests | Benchmark integration tests | `mvn -Pbenchmarks clean test` |
| JMH packaging | Benchmark artifact | `mvn -Pbenchmarks clean package` |
## 13. Failure investigation
When a test fails:
1. Identify the failing test class and method.
2. Reproduce the failure independently.
3. Inspect the complete stack trace.
4. Determine whether the issue is functional, environmental, concurrency-related, or configuration-related.
5. Check whether the failure is reproducible.
6. Correct the underlying issue.
7. Run the targeted test again.
8. Run the complete regression suite.
9. Record the evidence.
Do not hide failures by skipping tests or relaxing security constraints without an approved change.
## 14. Acceptance principles
A change is ready for acceptance when:
- Relevant targeted tests pass.
- The full regression suite passes where required.
- Security behavior remains intact.
- Tenant-context separation remains intact.
- Resource limits remain enforced.
- Lifecycle behavior remains correct.
- Integration behavior remains compatible.
- Performance claims are supported by reproducible measurements.
- Known limitations are recorded accurately.
