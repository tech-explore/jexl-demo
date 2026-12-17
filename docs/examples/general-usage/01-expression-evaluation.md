# Example 01 — Expression Evaluation
## Purpose
This example demonstrates direct expression evaluation using the restricted Apache Commons JEXL engine supplied by JEXL-Demo.
It covers:
- Arithmetic expressions.
- Comparisons and Boolean logic.
- Conditional expressions.
- String composition and comparison.
- Pattern matching.
- Combined business-rule expressions.
The example uses the existing console application and its predefined scalar variables.
## Prerequisites
- Java 21.
- Apache Maven 3.9 or later.
- Project dependencies resolved by Maven.
Run all commands from the project root.
## 1. Start the console demonstration
Run the predefined expression catalogue:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```
The application creates the restricted JEXL engine using `RestrictedJexlEngine.create()` and evaluates each predefined expression against its corresponding variable map.
## 2. Arithmetic expression
Expression:
```javascript
unitPrice * quantity
```
Input variables:
| Variable | Value |
| --- | --- |
| `unitPrice` | 19.95 |
| `quantity` | 3 |
Expected result:
```javascript
59.85
```
This example demonstrates arithmetic evaluation using scalar numeric values.
## 3. Comparison and Boolean logic
Expression:
```javascript
temperature >= lowerLimit && temperature <= upperLimit
```
Input variables:
| Variable | Value |
| --- | --- |
| `temperature` | 22 |
| `lowerLimit` | 18 |
| `upperLimit` | 26 |
Expected result:
```javascript
true
```
The expression evaluates both comparisons and combines them with Boolean AND.
## 4. Conditional expression
Expression:
```javascript
score >= passMark ? 'PASS' : 'REVIEW'
```
Input variables:
| Variable | Value |
| --- | --- |
| `score` | 82 |
| `passMark` | 70 |
Expected result:
```javascript
PASS
```
The conditional expression selects a result based on the comparison.
## 5. String comparison
Expression:
```javascript
region == 'EU' && currency == 'EUR'
```
Input variables:
| Variable | Value |
| --- | --- |
| `region` | `EU` |
| `currency` | `EUR` |
Expected result:
```javascript
true
```
## 6. String composition
Expression:
```javascript
firstName + ' ' + lastName + ' (' + region + ')'
```
Input variables:
| Variable | Value |
| --- | --- |
| `firstName` | `Jordan` |
| `lastName` | `Lee` |
| `region` | `EU` |
Expected result:
```javascript
Jordan Lee (EU)
```
## 7. Pattern matching
Expression:
```javascript
reference =~ '^ORD-[0-9]{4}-[0-9]{4}$'
```
Input:
| Variable | Value |
| --- | --- |
| `reference` | `ORD-2026-0042` |
Expected result:
```javascript
true
```
This demonstrates JEXL pattern matching against a supplied string.
## 8. Combined business rule
Expression:
```javascript
enabled && status == 'ACTIVE' && code =~ '^INV-[0-9]{4}$' ? 'Accepted' : 'Review'
```
Input variables:
| Variable | Value |
| --- | --- |
| `enabled` | `true` |
| `status` | `ACTIVE` |
| `code` | `INV-4821` |
Expected result:
```javascript
Accepted
```
If any of the conditions is false, the expression selects `Review`.
## 9. Interactive evaluation
Start the interactive console:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```
The interactive mode provides a fixed catalogue of predefined scalar variables.
Useful commands:
| Command | Purpose |
| --- | --- |
| `:help` | Display the expression catalogue and commands. |
| `:vars` | Display available variables and values. |
| `:examples` | Display predefined expressions. |
| `:q` or `:quit` | Exit the interactive prompt. |
For example, enter:
```javascript
unitPrice * quantity
```
Expected result:
```javascript
59.85
```
The interactive application does not expose arbitrary Java application objects.
## 10. Security behavior
The demonstration uses the project's restricted engine configuration:
- `JexlPermissions.NONE`.
- `JexlSandbox(false)`.
- Strict evaluation.
- Non-silent evaluation.
- No debug expression source exposure.
The console also executes security probes intended to demonstrate rejection of unsupported reflective, method, and collection access.
The restricted configuration is a deny-by-default defense-in-depth measure. It is not a certified JVM sandbox or an operating-system isolation boundary.
Do not expose hostile expressions to this in-process proof of concept without a separately designed and validated isolation boundary.
## 11. Implementation reference
The example uses the following existing project class:
```javascript
src/main/java/org/xplore/bluesky/poc/jexl/demo/JexlExpressionDemo.java
```
The restricted engine is implemented in:
```javascript
src/main/java/org/xplore/bluesky/poc/notification/rendering/RestrictedJexlEngine.java
```
## 12. Verification
Run the console example:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```
Run the automated test suite:
```javascript
mvn clean test
```
The expected expression results are listed in the individual examples above. The security probes should be rejected by the configured restricted profile.
## Limitations
This example demonstrates expression evaluation against predefined scalar values. It does not demonstrate:
- Arbitrary Java object access.
- Application authentication or authorization.
- Tenant resolution or tenant data access.
- Persistent expression storage.
- Remote expression execution.
- Hard CPU or memory isolation.