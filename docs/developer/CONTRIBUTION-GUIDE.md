# JEXL-Demo — Contribution Guide
## 1. Purpose
This guide defines the development and contribution conventions for JEXL-Demo.
It applies to application code, tests, build configuration, technical documentation, examples, and maintenance work.
## 2. General principles
Contributions should:
1. Preserve the approved project architecture.
2. Maintain Java 21 compatibility.
3. Use Maven as the only build system.
4. Preserve security restrictions.
5. Preserve resource-control boundaries.
6. Include appropriate tests for behavior changes.
7. Keep documentation consistent with the implementation.
8. Avoid unrelated changes in a task-specific commit.
9. Preserve historical benchmark and test evidence.
10. Clearly distinguish verified results from assumptions.
## 3. Development environment
Use the versions specified by the project POM and development setup guide.
Required baseline:
- Java 21.
- Apache Maven 3.9 or later.
- Apache Commons JEXL 3.7.1.
- JUnit Jupiter 5.11.4.
- Spring Boot dependency management 4.1.3.
Do not independently upgrade dependencies without an approved change.
## 4. Java coding conventions
### 4.1 Language and formatting
- Use Java 21.
- Use exactly two spaces per indentation level.
- Preserve the established package structure.
- Use descriptive class and method names.
- Avoid unnecessary code wrapping.
- Prefer readable, compact enterprise-style code.
- Avoid placeholder implementations and incomplete stubs.
### 4.2 Lombok conventions
Use Lombok constructor-related annotations for ordinary dependency-injected classes where appropriate.
Preferred:
```javascript
@RequiredArgsConstructor
public class ExampleService {
  private final ExampleRepository repository;
}
```
Use explicit constructors when they enforce:
- Resource ownership.
- Initialization requirements.
- Validation rules.
- Backward compatibility.
Avoid using `@AllArgsConstructor` on service or lifecycle-managed classes when it exposes internal resources or permits invalid construction.
### 4.3 Source-file author signature
Every newly created Java source file must contain the following author signature block at the beginning of the file:
```javascript
/*
 * @author Murali Krishna Punaganti Venkata (AI assisted)
 * Created at: dd/MM/yyyy (Weekday) HH:mm
 */
```
Replace the example timestamp with the actual file creation date, weekday, and time.
Preserve existing signatures when modifying existing source files.
## 5. Package and module conventions
Follow the existing package hierarchy.
The primary rendering package is:
```javascript
org.xplore.bluesky.poc.notification.rendering
```
Other packages should follow the existing functional separation, including:
```javascript
org.xplore.bluesky.poc.jexl
org.xplore.bluesky.poc.jexl.spring
org.xplore.bluesky.poc.jexl.resource
org.xplore.bluesky.poc.jexl.benchmark
```
Do not introduce a new architectural layer or package hierarchy without justification and approval.
## 6. Testing expectations
Every behavior change should include appropriate tests.
Depending on the change, tests may cover:
- Normal behavior.
- Invalid input.
- Boundary conditions.
- Security restrictions.
- Concurrent access.
- Resource exhaustion.
- Lifecycle and shutdown.
- Integration behavior.
- Regression behavior.
Use JUnit Jupiter and the existing project testing conventions.
Run the most relevant targeted tests first, followed by the full regression suite.
```javascript
mvn clean test
```
For benchmark-profile changes:
```javascript
mvn -Pbenchmarks clean test
```
Do not remove or weaken existing regression tests to make a change pass.
## 7. Security contribution requirements
Security-related changes require particular care.
- Preserve deny-by-default JEXL permissions.
- Preserve sandbox restrictions.
- Do not expose arbitrary Java application objects through rendering contexts.
- Do not introduce unrestricted reflection or static access.
- Do not bypass expression validation.
- Do not disable resource limits.
- Do not treat output encoding as general-purpose HTML sanitization.
- Do not claim complete JVM sandboxing.
Any proposed change to security behavior must include a documented rationale, tests, and an explicit review of its effect on existing restrictions.
## 8. Resource and lifecycle requirements
Changes involving execution, concurrency, caching, or resource ownership must consider:
- Bounded resource usage.
- Cache capacity.
- Executor behavior.
- Timeout semantics.
- Rejection behavior.
- Cancellation behavior.
- Shutdown behavior.
- Resource cleanup.
- Concurrent request isolation.
Do not introduce unbounded queues, uncontrolled thread creation, or unmanaged resource ownership.
Do not claim hard CPU or memory isolation from in-process resource controls.
## 9. Documentation conventions
Documentation should:
- Describe implemented behavior accurately.
- Use the established documentation hierarchy.
- Distinguish current authoritative documentation from historical records.
- Include executable commands where appropriate.
- Explain external dependencies where examples require them.
- Preserve known limitations.
- Avoid unsupported capability claims.
- Maintain valid relative links.
Use the appropriate documentation location:
```javascript
docs/
├── user/
├── architecture/
├── technical/
├── examples/
├── developer/
├── reference/
└── archive/
```
Do not place story-specific patch instructions in primary user or developer documentation.
Historical implementation records should be retained in their designated archive locations.
## 10. Git contribution workflow
Before making changes:
```javascript
git status
git branch --show-current
```
Review existing modifications before editing.
After making changes:
```javascript
git status
git diff
```
Stage only the files belonging to the intended task:
```javascript
git add <specific-files-or-directory>
```
Review staged changes:
```javascript
git diff --staged
```
Commit with a meaningful message:
```javascript
git commit -m "Describe the logical change"
```
Verify:
```javascript
git status
git log --oneline -5
```
### Commit message examples
| Change | Example |
| --- | --- |
| Feature | `Add notification rendering examples` |
| Bug fix | `Fix rendering context validation` |
| Tests | `Add concurrent rendering regression tests` |
| Documentation | `Add developer build and testing guides` |
| Refactoring | `Refactor expression compiler lifecycle` |
| Build | `Update Maven benchmark configuration` |
Keep each commit limited to one logical change.
Avoid broad staging commands when unrelated or temporary files exist in the working tree.
## 11. Pull request or change review checklist
Before submitting a contribution, verify:
- Scope matches the approved task.
- No unrelated files are included.
- Java 21 compatibility is preserved.
- Maven configuration is consistent.
- Existing security restrictions are preserved.
- Resource-control behavior is preserved.
- Appropriate tests have been added or updated.
- Targeted tests have passed.
- Full regression tests have passed where required.
- Documentation reflects actual implementation.
- No unsupported capability claims are introduced.
- Git diff has been reviewed.
- Commit message accurately describes the change.
## 12. Changes requiring explicit approval
The following should not be introduced as incidental changes:
- Production architecture redesign.
- Changes to security enforcement.
- Changes to sandbox permissions.
- Changes to resource-control defaults.
- Dependency upgrades.
- New runtime capabilities.
- Changes to public API contracts.
- New external integrations.
- Changes to benchmark acceptance thresholds.
Such changes require a separately defined and approved scope.
## 13. Contribution completion
A contribution is complete when:
1. The approved scope has been implemented.
2. Relevant tests have passed.
3. Regression behavior has been reviewed.
4. Documentation has been updated where necessary.
5. Changes have been reviewed.
6. The commit has been created.
7. Verification evidence is available.
Do not describe a change as committed, pushed, or verified unless that action has actually been completed.
