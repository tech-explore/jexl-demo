# Installation and Setup
## 1. Prerequisites
The project requires:
- Java Development Kit (JDK) 21
- Apache Maven 3.9 or later
- Network access for the first dependency-resolution run
Verify the installed tools:
```javascript
java -version
mvn -version
```
Ensure Maven is using the intended Java 21 installation.
## 2. Obtain and open the project
Extract the supplied project archive and change to the directory containing `pom.xml`:
```javascript
cd jexl-demo
```
All commands in this guide are run from that project root.
The repository does not require a Maven Wrapper; use an installed Maven executable.
## 3. Build and run tests
Run the complete Maven test lifecycle:
```javascript
mvn clean test
```
A successful Maven exit code indicates that the tests included in that run passed. Review the test summary and retain the output as verification evidence.
To compile and package the application:
```javascript
mvn clean package
```
## 4. Run the fixed console demonstration
Run:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```
The program evaluates nine fixed expressions, prints their results or rejections, and runs selected security probes.
The output identifies the Java and JEXL versions and displays an experimental-security-profile warning.
## 5. Run the interactive console
Run:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```
At the `jexl>` prompt, enter an expression using the predefined variables printed at startup.
Available commands:
| Command | Action |
| --- | --- |
| `:help` | Show the expression catalogue and commands |
| `:examples` | Show the example expressions |
| `:vars` | Show predefined variables |
| `:q` or `:quit` | Exit |
The demo reads expressions from standard input. An environment without an interactive terminal may not be suitable for an interactive session.
## 6. Optional benchmark profile
The POM defines a `benchmarks` Maven profile that adds JMH dependencies and benchmark sources.
It is not required for the ordinary console demo or the normal test command.
Consult the project benchmark documentation before running benchmark tasks. Benchmark results are not a substitute for functional tests.
## 7. Next steps
- Read the [User Manual](USER-MANUAL.md) for the console workflow and rendering API.
- Read the [Configuration Guide](CONFIGURATION-GUIDE.md) before importing the Spring adapter.
- Use [Troubleshooting](TROUBLESHOOTING.md) if dependency resolution, compilation, tests, or rendering fail.