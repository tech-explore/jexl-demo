# JEXL-Demo — Build and Test Guide
## 1. Purpose
This document provides the Maven commands used to compile, test, package, and execute JEXL-Demo.
It distinguishes the standard Maven build from benchmark-profile execution.
All commands are intended to be executed from the repository root.
## 2. Standard build
### 2.1 Clean and compile
```javascript
mvn clean compile
```
Removes previous Maven build output and compiles the main application source.
### 2.2 Compile test sources
```javascript
mvn test-compile
```
Compiles main and test source code without executing tests.
### 2.3 Run the complete test suite
```javascript
mvn clean test
```
This is the standard full regression command.
It performs:
1. Clean.
2. Main source compilation.
3. Test source compilation.
4. JUnit test execution.
5. Surefire report generation.
### 2.4 Package the application
```javascript
mvn clean package
```
Builds the project and executes the standard test lifecycle before packaging.
## 3. Execute individual tests
The project uses JUnit Jupiter and Maven Surefire.
Use the `-Dtest` property to select a test class.
Examples:
```javascript
mvn -Dtest=ExpressionTemplateRendererTest test
```
```javascript
mvn -Dtest=TenantContextIsolationTest test
```
```javascript
mvn -Dtest=SecurityRegressionBaselineTest test
```
Execute multiple selected test classes:
```javascript
mvn -Dtest=TenantContextIsolationTest,ConcurrencyLifecycleAcceptanceTest test
```
Use the exact class names present under `src/test/java`.
## 4. Execute the console demonstration
Run the predefined expression examples:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```
Start the interactive expression prompt:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```
## 5. Benchmark Maven profile
The repository defines a Maven profile named:
```javascript
benchmarks
```
This profile adds:
- JMH dependencies.
- JMH annotation processing.
- `src/jmh/java` as a source directory.
- `src/jmh-test/java` as a test source directory.
- Maven Shade configuration for the executable benchmark JAR.
### 5.1 Run benchmark-profile tests
```javascript
mvn -Pbenchmarks clean test
```
This includes the additional benchmark-profile test sources.
### 5.2 Package benchmark artifacts
```javascript
mvn -Pbenchmarks clean package
```
The configured Maven Shade execution creates:
```javascript
target/benchmarks.jar
```
### 5.3 Execute the JMH benchmark JAR
After successful packaging:
```javascript
java -jar target/benchmarks.jar
```
Run a selected benchmark:
```javascript
java -jar target/benchmarks.jar CoreExpressionBenchmark
```
JMH execution is performance measurement, not a substitute for functional regression testing.
## 6. Integration workload harness
The repository contains separate integration workload runners.
These are located under:
```javascript
src/jmh/java/org/xplore/bluesky/poc/jexl/benchmark/integration/
```
### 6.1 Integration harness foundation
```javascript
mvn -Pbenchmarks exec:java \
  -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationHarnessFoundation \
  -Dexec.classpathScope=runtime
```
### 6.2 Single-thread workload
```javascript
mvn -Pbenchmarks exec:java \
  -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationSingleThreadWorkload \
  -Dexec.classpathScope=runtime
```
### 6.3 Concurrent workload
```javascript
mvn -Pbenchmarks exec:java \
  -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationConcurrentWorkload \
  -Dexec.classpathScope=runtime
```
### 6.4 Stress workload
```javascript
mvn -Pbenchmarks exec:java \
  -Dexec.mainClass=org.xplore.bluesky.poc.jexl.benchmark.integration.IntegrationStressWorkload \
  -Dexec.classpathScope=runtime
```
These runners measure different aspects of the integration execution path. Do not treat their results as interchangeable with JMH microbenchmark results.
## 7. Test report locations
Maven Surefire writes test reports under:
```javascript
target/surefire-reports/
```
Typical outputs include:
```javascript
TEST-<test-class>.xml
<test-class>.txt
```
Use these reports to inspect individual test outcomes.
### 7.1 Interpret test results
| Result | Meaning |
| --- | --- |
| Tests run | Total number of executed tests |
| Failures | Assertions that did not pass |
| Errors | Unexpected execution exceptions |
| Skipped | Tests not executed |
| BUILD SUCCESS | Maven lifecycle completed successfully |
| BUILD FAILURE | At least one build or lifecycle goal failed |
A successful Maven build does not by itself establish performance acceptance or production security certification.
## 8. Troubleshooting
### 8.1 Wrong Java version
Check:
```javascript
java -version
mvn -version
```
Ensure Maven is using JDK 21.
### 8.2 Dependency resolution failure
Try:
```javascript
mvn dependency:resolve
```
Inspect Maven settings and repository connectivity.
### 8.3 Test failure
Run the affected test independently:
```javascript
mvn -Dtest=<TestClassName> test
```
Inspect the corresponding report under:
```javascript
target/surefire-reports/
```
Do not suppress or skip failing tests merely to obtain a successful build.
### 8.4 Benchmark JAR missing
Run:
```javascript
mvn -Pbenchmarks clean package
```
Then check:
```javascript
ls -l target/benchmarks.jar
```
### 8.5 Benchmark command does not find a class
Confirm:
- The `benchmarks` profile is enabled.
- The class is under the configured JMH source directory.
- The build completed successfully.
- The benchmark class is included in the generated benchmark metadata.
## 9. Verification discipline
Before accepting a build or test result, record:
- Git commit hash.
- Java version.
- Maven version.
- Command executed.
- Build result.
- Tests run.
- Failures.
- Errors.
- Skipped tests.
- Relevant report paths.
For performance testing, also record the operating system, CPU, memory, JVM arguments, workload parameters, warm-up, and measurement configuration.
Do not claim performance improvements without comparable measurements.
