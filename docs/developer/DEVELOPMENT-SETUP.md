# JEXL-Demo — Development Setup
## 1. Purpose
This guide describes how to prepare a local development environment for JEXL-Demo.
It covers the required tools, repository setup, Java configuration, Maven dependency resolution, and initial project verification.
## 2. Technology baseline
The current repository baseline uses:
| Component | Requirement |
| --- | --- |
| Java | JDK 21 |
| Maven | Apache Maven 3.9 or later |
| Apache Commons JEXL | 3.7.1 |
| JUnit Jupiter | 5.11.4 |
| Spring Boot dependency management | 4.1.3 |
| JMH | 1.37, benchmark profile only |
| Logging | SLF4J 2.0.17 with Log4j2 2.25.3 |
| Build system | Maven |
| Source encoding | UTF-8 |
The project is Maven-based. Gradle is not supported by this repository.
The Maven project version is `0.8.0`. This is distinct from the Spring Boot dependency-management version.
## 3. Required software
Install:
1. JDK 21.
2. Apache Maven 3.9 or later.
3. Git.
4. An IDE or source editor supporting Java 21 and Maven.
An IDE is optional. All documented build and test operations can be performed using Git Bash and Maven.
## 4. Verify Java installation
Open Git Bash and execute:
```javascript
java -version
javac -version
```
Confirm that both commands report Java 21.
Verify the Java compiler is available:
```javascript
which java
which javac
```
Check the `JAVA_HOME` environment variable:
```javascript
echo "$JAVA_HOME"
```
If it is not configured, configure it to point to the installed JDK 21 directory.
For example, adapt the following to the actual installation path:
```javascript
export JAVA_HOME="/c/Program Files/Java/jdk-21"
export PATH="$JAVA_HOME/bin:$PATH"
```
Verify again:
```javascript
java -version
javac -version
```
## 5. Verify Maven installation
Execute:
```javascript
mvn -version
```
Confirm:
- Maven version is 3.9 or later.
- Maven is using Java 21.
- Java home points to the intended JDK.
Maven must run using JDK 21, not an older JRE or JDK.
## 6. Clone the repository
If the repository is not already available locally:
```javascript
git clone <repository-url>
cd jexl-demo
```
If the repository is already available:
```javascript
cd /path/to/jexl-demo
```
Verify the repository root:
```javascript
git rev-parse --show-toplevel
```
Check the current branch and working tree:
```javascript
git branch --show-current
git status
```
## 7. Inspect project configuration
The primary Maven configuration is:
```javascript
pom.xml
```
The project uses the following source structure:
```javascript
jexl-demo/
├── pom.xml
├── README.md
├── RELEASE-NOTES.md
├── src/
│   ├── main/
│   │   ├── java/
│   │   └── resources/
│   ├── test/
│   │   └── java/
│   ├── jmh/
│   │   └── java/
│   └── jmh-test/
│       └── java/
├── docs/
├── benchmark-results/
└── target/
```
`src/jmh/java` and `src/jmh-test/java` are included through the Maven `benchmarks` profile.
## 8. Resolve Maven dependencies
From the repository root:
```javascript
mvn dependency:resolve
```
The first Maven execution may require internet access to download dependencies.
If dependency resolution fails, verify:
- Internet connectivity.
- Maven repository availability.
- Proxy configuration, if applicable.
- Maven settings in `~/.m2/settings.xml`.
## 9. Initial project verification
Run the standard build and test suite:
```javascript
mvn clean test
```
This verifies compilation and executes the standard test suite.
The benchmark profile is not enabled by this command.
## 10. IDE setup
Import the repository as an existing Maven project.
Configure the IDE to use:
- Project SDK: Java 21.
- Language level: Java 21.
- Maven installation: Apache Maven 3.9 or later.
- Source encoding: UTF-8.
Allow the IDE to resolve Maven dependencies using the repository's `pom.xml`.
Do not manually introduce alternate dependency versions without an approved project change.
## 11. Development environment checklist
| Check | Expected result |
| --- | --- |
| JDK installation | Java 21 |
| Java compiler | Java 21 |
| Maven installation | 3.9 or later |
| Maven runtime | Java 21 |
| Git | Available |
| Repository root | Correct JEXL-Demo directory |
| Maven dependencies | Resolved |
| Standard build and tests | Successful |
## 12. Important development constraints
- Use Maven only.
- Maintain Java 21 compatibility.
- Preserve the existing JEXL security configuration.
- Do not weaken sandbox restrictions to make tests pass.
- Do not disable resource limits to improve benchmark results.
- Keep production code changes separate from documentation-only changes.
- Preserve existing benchmark evidence and historical reports.
- Treat the repository's approved architecture and technical documentation as authoritative.
