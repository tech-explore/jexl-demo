# JEXL-007.4 — Performance Benchmarking Strategy
**Project:** JEXL Demo
**Documentation Release:** 0.8.19
**Maven Baseline Version:** 0.8.0
**Target Platform:** Java 21, Spring Boot 4.1.3, Maven, Log4j2
**Document Version:** 0.2
**Status:** Approved
**Work Item:** JEXL-007.4 — Performance Benchmarking
---
## Approval and execution status
**Strategy status:** Approved
**Document version:** 0.2
**Approval date:** 25 November 2026
The performance benchmarking strategy is approved.
The approved strategy establishes JMH as the primary JVM microbenchmarking approach and provides for a separate integration-load harness where application-level behavior must be measured. Benchmark coverage must distinguish JEXL core execution from Spring integration overhead.
Approval of this strategy does not mean that benchmark code has been implemented, benchmarks have been executed, or performance targets have been achieved.
The following remain pending:
- Benchmark harness implementation.
- Reproducible benchmark inputs and environment documentation.
- Cold-compilation and warm-cache measurements.
- Rendering and directive benchmark execution.
- Concurrent-load measurements.
- Throughput and latency reporting, including median, p95 and p99 where applicable.
- Resource and allocation measurements.
- Review of measured results.
- Establishment and approval of performance acceptance thresholds based on baseline evidence.
No performance threshold is considered achieved until the corresponding benchmark has been executed and its results reviewed.
## 1. Purpose
This document defines the approved-target benchmarking strategy for JEXL-007 Spring Boot integration.
The objectives are to:
1. Establish a reproducible performance baseline for the existing JEXL implementation.
2. Measure expression compilation performance and compilation-cache benefits.
3. Measure template-rendering performance.
4. Evaluate concurrent execution and executor saturation.
5. Measure resource consumption under normal, high-load and boundary conditions.
6. Measure Spring integration overhead independently from core JEXL performance.
7. Identify performance regressions introduced by JEXL-007.
8. Establish evidence-based performance acceptance criteria.
The strategy covers both JEXL core performance and Spring Boot integration performance.
No benchmark results or achieved performance targets are claimed in this document.
## 2. Approved benchmarking decisions
The following decisions are incorporated into this revision.
| Decision | Approved approach |
| --- | --- |
| JVM benchmarking tool | JMH (Java Microbenchmark Harness) |
| Integration/load testing | Separate integration-load harness |
| Performance thresholds | Establish after measuring and reviewing JEXL-006 baseline |
| Benchmark scope | Both core JEXL performance and Spring integration overhead |
| Baseline | Accepted JEXL-006 implementation |
| Target | JEXL-007 Spring-integrated implementation |
### 2.1 JMH
JMH will be the primary tool for JVM microbenchmarks.
It will be used for:
- Expression compilation.
- Compilation-cache lookup.
- Expression evaluation.
- Rendering-context creation.
- Template rendering.
- Repeated rendering.
- Cache contention.
- In-process concurrent execution.
The JMH version and Maven integration will be selected during implementation after compatibility verification.
### 2.2 Separate integration-load harness
A separate integration-load harness will be used for application-level workload testing.
It will cover:
- Concurrent rendering requests.
- Sustained request workloads.
- Burst workloads.
- Executor saturation.
- Timeout and rejection behavior.
- End-to-end application-service invocation.
If HTTP endpoints are included, HTTP performance will be measured separately from in-process Java method invocation.
JMH results must not be presented as HTTP load-test results.
## 3. Benchmarking principles
### 3.1 Reproducibility
Every benchmark must record:
- JDK vendor and version.
- Java runtime options.
- Operating system and version.
- CPU model and available processors.
- Available memory.
- JVM heap settings.
- Application configuration.
- Benchmark tool and version.
- Test workload and input characteristics.
- Warm-up and measurement durations.
- Number of benchmark repetitions.
### 3.2 Separation of concerns
The following measurements must remain distinct:
- Expression compilation.
- Cached expression retrieval.
- Expression evaluation.
- Template rendering.
- Spring integration overhead.
- Concurrent execution.
- Resource-control overhead.
### 3.3 Functional equivalence
Both implementations must execute equivalent expressions, receive equivalent contexts and produce equivalent outputs.
Security restrictions and resource limits must not be disabled to improve benchmark results.
### 3.4 No premature optimization
The JEXL-006 baseline must be measured before performance targets are finalized.
Optimization decisions must be supported by measurements.
## 4. Benchmark architecture
The strategy contains four measurement layers.
| Layer | Measurement | Purpose |
| --- | --- | --- |
| Layer 1 — JEXL core | Compilation and evaluation | Core engine performance |
| Layer 2 — Renderer | Template parsing and rendering | Rendering overhead |
| Layer 3 — Compiler/cache | Cache hit, miss and eviction | Compilation reuse |
| Layer 4 — Spring integration | Bean-managed execution and lifecycle | Integration overhead |
### 4.1 Logical benchmark flow
```mermaid
flowchart TB
    A["Benchmark Controller"] --> B["Benchmark Workload"]
    B --> C["JEXL Core Benchmarks"]
    B --> D["Renderer Benchmarks"]
    B --> E["Compiler and Cache Benchmarks"]
    B --> F["Spring Integration Benchmarks"]

    C --> G["Execution Metrics"]
    D --> G
    E --> G
    F --> G

    G --> H["Result Collection"]
    H --> I["Statistical Analysis"]
    I --> J["Baseline Comparison"]
    J --> K["Performance Acceptance"]
```
The benchmark harness must not become part of the production rendering execution path.
## 5. Benchmark workload catalogue
### 5.1 Expression workloads
| ID | Workload | Description |
| --- | --- | --- |
| EXP-01 | Simple expression | Basic arithmetic or comparison |
| EXP-02 | Boolean expression | Multiple Boolean conditions |
| EXP-03 | Nested expression | Nested operators and conditions |
| EXP-04 | String expression | String comparison and concatenation |
| EXP-05 | Collection expression | Supported collection values |
| EXP-06 | Repeated expression | Same expression evaluated repeatedly |
| EXP-07 | Unique expressions | Different expression sources |
| EXP-08 | Near-limit expression | Expression near configured limits |
All expressions must comply with the existing sandbox policy.
### 5.2 Template workloads
| ID | Workload | Description |
| --- | --- | --- |
| TMP-01 | Static template | No embedded expressions |
| TMP-02 | Single expression | One `${...}` expression |
| TMP-03 | Multiple expressions | Several expressions |
| TMP-04 | Hash expression | `#{...}` expression |
| TMP-05 | Conditional template | One `$$if` directive |
| TMP-06 | Iteration template | One `$$for` directive |
| TMP-07 | Nested directives | Nested supported directives |
| TMP-08 | Mixed template | Expressions and directives |
| TMP-09 | Large template | Template near configured limits |
| TMP-10 | Repeated template | Same template with different contexts |
### 5.3 Rendering-context workloads
| ID | Context profile | Description |
| --- | --- | --- |
| CTX-01 | Small | Few primitive values |
| CTX-02 | Medium | Multiple primitive and string values |
| CTX-03 | Collection | Supported lists and maps |
| CTX-04 | Nested | Nested structures within limits |
| CTX-05 | Near-limit | Context close to configured limits |
| CTX-06 | Invalid | Unsupported or over-limit values |
Invalid workloads measure validation and rejection paths, not successful-render throughput.
## 6. Compilation and cache benchmarks
The approved architecture makes `ExpressionCompiler` the single compilation authority.
### 6.1 Cold compilation
Measure compilation when the expression is absent from the cache.
Scenarios:
- Single expression compilation.
- Unique expression sequences.
- Compilation after cache eviction.
- Valid and invalid expressions.
Metrics:
- Compilation latency.
- Compilation throughput.
- Compilation count.
- Failure count.
- CPU utilization.
### 6.2 Warm compilation and cache hits
Scenarios:
- Repeated access to one expression.
- Repeated access to a fixed expression set.
- Repeated template rendering.
- Concurrent access to the same expression.
Metrics:
- Cache-hit latency.
- Cache-hit ratio.
- Cache misses.
- Compilation count.
- Throughput.
- CPU utilization.
### 6.3 Cache pressure and eviction
Scenarios:
- Expression count below cache capacity.
- Expression count at cache capacity.
- Expression count above cache capacity.
- Continuous insertion of unique expressions.
- Frequent expressions mixed with unique expressions.
Metrics:
- Cache size.
- Eviction count, where available.
- Hit and miss ratios.
- Compilation count.
- Memory consumption.
- Throughput under pressure.
The cache must remain bounded.
### 6.4 Tenant-neutral cache verification
Use identical expression sources with different request-specific contexts.
Verify:
- Compiled expressions can be reused.
- Each evaluation receives its own context.
- Tenant-specific values are not cached.
- Cache reuse does not introduce cross-request data leakage.
This is both a performance and correctness test.
## 7. Rendering performance benchmarks
Measure rendering separately from compilation.
Scenarios:
- Static template rendering.
- One expression.
- Multiple expressions.
- Conditional rendering.
- Iterative rendering.
- Nested directives.
- Repeated rendering with changing contexts.
- Output near configured limits.
Metrics:
- Total rendering latency.
- Median latency.
- p95 latency.
- p99 latency.
- Throughput.
- Output size.
- Error count.
- CPU utilization.
- Allocation rate.
## 8. Concurrent execution benchmarks
The bounded executor must be tested under normal operation, saturation and overload.
### 8.1 Concurrency profiles
| Profile | Concurrent workload | Purpose |
| --- | --- | --- |
| CON-01 | 1 worker | Single-request baseline |
| CON-02 | Configured concurrency | Normal configured capacity |
| CON-03 | 2 × configured concurrency | Oversubscription |
| CON-04 | 4 × configured concurrency | Sustained overload |
| CON-05 | Burst workload | Sudden request arrival |
Concurrency must be derived from the actual configuration.
### 8.2 Tenant isolation
Each worker must use its own request-specific context.
Include:
- Different tenant identifiers.
- Different principal identifiers.
- Different input values.
- Repeated expression sources.
- Shared renderer.
- Shared compiler and cache.
Verify output correctness and isolation.
### 8.3 Executor saturation
Measure:
- Accepted executions.
- Rejected executions.
- Timeouts.
- Cancellation behavior.
- Worker utilization.
- Thread count.
- Latency of accepted executions.
Rejection under configured saturation is an expected possible outcome, not successful execution throughput.
### 8.4 Concurrent cache access
Test:
- Multiple workers requesting the same expression.
- Multiple workers requesting different expressions.
- Mixed cache-hit and cache-miss traffic.
- Concurrent cache pressure.
Verify thread safety, contention and compilation behavior.
## 9. Resource-control benchmarks
All resource controls remain enabled.
| ID | Resource control | Benchmark condition |
| --- | --- | --- |
| RES-01 | Maximum expression length | Below, at and above limit |
| RES-02 | Maximum context variables | Below, at and above limit |
| RES-03 | Maximum context string length | Below, at and above limit |
| RES-04 | Maximum context nesting depth | Below, at and above limit |
| RES-05 | Maximum collection entries | Below, at and above limit |
| RES-06 | Maximum expression nesting depth | Below, at and above limit |
| RES-07 | Maximum expression tokens | Below, at and above limit |
| RES-08 | Maximum expression operators | Below, at and above limit |
| RES-09 | Maximum rendered output length | Below, at and above limit |
| RES-10 | Execution timeout | Within and beyond timeout |
| RES-11 | Maximum concurrent evaluations | Within and beyond capacity |
| RES-12 | Maximum template iterations | Below, at and above limit |
Measure validation latency, rejection latency, CPU, memory allocation, exception frequency and effects on concurrent workloads.
## 10. Spring integration performance
Spring integration overhead must be measured independently from JEXL core performance.
### 10.1 Scenarios
- Direct core component invocation.
- Invocation through Spring-managed renderer.
- Direct compiler versus injected compiler.
- Application-service invocation, where present.
- Configuration-driven application initialization.
- Application startup.
- Application shutdown.
### 10.2 Comparison
| Comparison | Purpose |
| --- | --- |
| Direct renderer vs Spring-managed renderer | Integration overhead |
| Direct compiler vs injected compiler | Dependency-injection path overhead |
| Direct invocation vs application-service invocation | Service-layer overhead |
| Core initialization vs Spring application startup | Initialization cost |
Startup and shutdown must be reported separately from per-render latency.
## 11. JMH benchmark methodology
### 11.1 Benchmark isolation
Each JMH benchmark must isolate the operation being measured.
Avoid including unrelated work such as:
- Test-data generation.
- Logging.
- File access.
- Network calls.
- Benchmark-result serialization.
- Unrelated object initialization.
Where setup is not part of the target operation, use JMH setup facilities to keep it outside the measured method.
### 11.2 Warm-up and forks
- Use explicit warm-up iterations.
- Use measurement iterations.
- Use multiple independent JVM forks.
- Separate cold-start and steady-state benchmarks.
- Record JVM arguments and benchmark parameters.
Exact iteration counts and durations will be selected during harness implementation and documented with the results.
### 11.3 Benchmark modes
Choose modes according to the operation:
- Throughput for operations per unit time.
- Average time for average operation latency.
- Sample time for latency distribution analysis.
- Single-shot time for selected cold-start operations.
Do not compare results produced by different benchmark modes as though they were equivalent.
### 11.4 Concurrency
Use JMH thread parameters for controlled in-process concurrency tests.
Use the separate integration-load harness for application-level and HTTP workloads.
JMH concurrency tests must not be described as end-to-end network load tests.
## 12. Measurement methodology
### 12.1 Cold and warm measurements
**Cold measurements:**
- Initial compilation.
- Empty cache.
- First rendering.
- Initial Spring application startup.
**Warm measurements:**
- Populated cache.
- Repeated expression requests.
- Repeated template rendering.
- Steady-state concurrent execution.
Report cold and warm results separately.
### 12.2 Repetition
- Run benchmarks multiple times.
- Record individual runs.
- Report median and percentile statistics where applicable.
- Investigate substantial run-to-run variation.
- Preserve raw output.
### 12.3 Environment control
- Avoid unrelated CPU-intensive workloads.
- Keep JVM heap settings consistent.
- Use the same JDK distribution and version.
- Record garbage-collection settings.
- Record processor and memory availability.
- Qualify comparisons made across different environments.
## 13. Metrics and reporting
### 13.1 Mandatory metrics
| Metric | Description |
| --- | --- |
| Throughput | Successful operations per second |
| Average latency | Arithmetic mean latency |
| Median latency | 50th percentile |
| p95 latency | 95th percentile |
| p99 latency | 99th percentile |
| CPU utilization | CPU consumption |
| Heap usage | Heap consumption |
| Allocation rate | Allocated bytes per second |
| GC activity | Collection count and pause duration |
| Thread count | Active and peak threads |
| Compilation count | Expression compilation count |
| Cache hit ratio | Hits relative to lookups |
| Rejection count | Rejected executions |
| Timeout count | Timed-out executions |
| Error count | Failed operations |
If a metric cannot be obtained, record the limitation instead of fabricating a value.
### 13.2 Result record
Each result must record:
- Benchmark ID.
- Implementation and source revision.
- Environment.
- JDK version.
- Configuration.
- Workload.
- Concurrency.
- Cache state.
- Throughput.
- Median latency.
- p95 latency.
- p99 latency.
- Memory.
- CPU.
- Errors, rejections and timeouts.
- Notes and anomalies.
## 14. Baseline and target comparison
### 14.1 Baseline
Use the accepted JEXL-006 implementation as the baseline.
The exact source revision and build configuration must be recorded.
### 14.2 Target
The JEXL-007 target must include:
- Spring Boot integration.
- Single compilation authority.
- Renderer delegation to `ExpressionCompiler`.
- Bounded tenant-neutral compilation cache.
- Existing sandbox restrictions.
- Existing rendering-context validation.
- Bounded concurrent execution.
### 14.3 Comparison categories
Compare:
1. Compilation latency.
2. Cache-hit latency.
3. Rendering latency.
4. Throughput.
5. Concurrent execution latency.
6. CPU consumption.
7. Memory consumption.
8. Allocation rate.
9. Rejection and timeout behavior.
10. Application startup and shutdown.
Report absolute values and relative differences.
## 15. Performance threshold policy
**Approved decision: establish numerical thresholds after measuring the JEXL-006 baseline.**
No arbitrary numerical targets are introduced at this stage.
### 15.1 Threshold-setting procedure
1. Execute the JEXL-006 benchmark suite.
2. Validate benchmark repeatability.
3. Review baseline measurements.
4. Identify critical workloads.
5. Propose acceptable latency and throughput targets.
6. Propose CPU and memory budgets.
7. Define regression tolerances.
8. Obtain approval for the threshold set.
9. Execute JEXL-007 target benchmarks.
10. Evaluate the target against the approved thresholds.
Thresholds must not be retroactively adjusted merely to make an unfavorable result pass.
### 15.2 Mandatory performance acceptance conditions
- Functionally equivalent output.
- No regression in sandbox enforcement.
- No regression in tenant-context isolation.
- Bounded compilation cache.
- Demonstrated cache reuse.
- No unbounded memory growth under cache pressure.
- Configured concurrency respected.
- Predictable overload behavior.
- Execution timeout remains effective.
- Resource limits remain enforced.
- No uncontrolled thread growth.
- No resource leak under repeated execution and shutdown.
- Reproducible performance results.
- Significant regressions resolved or explicitly accepted.
## 16. Failure and anomaly handling
Investigate:
- Unexpected compilation duplication.
- Cache contention.
- Excessive garbage collection.
- Increased allocation.
- Unexpected thread growth.
- Executor saturation under expected load.
- Increased rejection or timeout rates.
- Significant p95 or p99 degradation.
- Memory growth during sustained execution.
- Differences between cold and warm performance.
Record reproduction steps, benchmark output, suspected component, root-cause analysis, corrective action and retest evidence.
## 17. Benchmark execution sequence
| Sequence | Activity | Deliverable |
| --- | --- | --- |
| B01 | Establish JEXL-006 baseline | Baseline measurements |
| B02 | Benchmark core compilation | Compilation profile |
| B03 | Benchmark cache behavior | Cache profile |
| B04 | Benchmark template rendering | Rendering profile |
| B05 | Benchmark context validation | Context overhead profile |
| B06 | Benchmark concurrency using JMH | In-process concurrency profile |
| B07 | Benchmark application-level load | Integration-load profile |
| B08 | Benchmark executor saturation | Overload profile |
| B09 | Benchmark resource boundaries | Resource-control profile |
| B10 | Benchmark Spring integration | Integration overhead profile |
| B11 | Compare JEXL-006 and JEXL-007 | Comparative report |
| B12 | Approve numerical thresholds | Performance criteria |
| B13 | Final performance acceptance | Acceptance evidence |
## 18. Deliverables
JEXL-007.4 must produce:
1. JMH benchmark module or harness.
2. Separate integration-load harness.
3. Reproducible workload definitions.
4. JEXL-006 baseline results.
5. JEXL-007 target results.
6. Cache performance report.
7. Rendering performance report.
8. Concurrent execution and saturation report.
9. Resource-control performance report.
10. Spring integration overhead report.
11. Baseline-versus-target comparison report.
12. Approved numerical performance thresholds.
13. Performance acceptance record.
Repository paths must follow existing project conventions after source inspection.
## 19. Dependencies and sequencing
Benchmark design can proceed before implementation, but execution depends on:
- JEXL-007.1 architecture reconciliation.
- JEXL-007.2 dependency injection and configuration.
- JEXL-007.3 concurrent execution integration.
- Approved compiler/renderer integration.
- Stable JEXL-006 baseline source.
Benchmark-only changes must not unnecessarily alter production code.
## 20. Current status
| Item | Status |
| --- | --- |
| Benchmarking objectives | Defined |
| JMH selected | APPROVED |
| Separate integration-load harness | APPROVED |
| Benchmark scope: core and Spring | APPROVED |
| Baseline-first threshold policy | APPROVED |
| Workload catalogue | Defined |
| Cache benchmarks | Defined |
| Rendering benchmarks | Defined |
| Concurrency benchmarks | Defined |
| Resource-control benchmarks | Defined |
| Spring integration benchmarks | Defined |
| Numerical thresholds | Pending baseline |
| Benchmark harness implementation | Pending |
| Benchmark execution | Pending |
| Performance acceptance | Pending |
**Overall status:** Approved