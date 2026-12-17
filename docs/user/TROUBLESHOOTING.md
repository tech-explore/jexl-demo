# Troubleshooting
## 1. Maven cannot resolve dependencies
**Symptoms:** Maven reports transfer failures, unresolved artifacts, or repository errors.
**Checks:**
1. Confirm network access.
2. Run `mvn -version` and verify Maven is using the expected Java 21 installation.
3. Check corporate proxy, mirror, and repository settings in Maven's `settings.xml`.
4. Retry from the project root:
```javascript
mvn -U clean test
```
Do not delete the local Maven repository as a first response. Identify the failing artifact and repository from the error output.
## 2. Java version or compilation errors
**Symptoms:** Maven reports an unsupported release, invalid target, or compiler errors.
**Checks:**
- Confirm `java -version` reports Java 21.
- Confirm `mvn -version` reports the Java home Maven actually uses.
- The POM configures `maven.compiler.release` as `21`.
- Re-run `mvn clean test` after correcting the selected JDK.
## 3. Tests fail
**Checks:**
1. Identify the first failing test and preserve the complete assertion or stack trace.
2. Distinguish an assertion failure from dependency, compilation, or environment failure.
3. Re-run the targeted test when diagnosing, then run the full suite:
```javascript
mvn clean test
```
A passing targeted test does not establish that the full suite passes.
## 4. Interactive mode does not start
Use the exact command from the project root:
```javascript
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```
Check that `--interactive` is supplied as the exec plugin argument, not as a Maven lifecycle phase.
The demo reads expressions from standard input. An environment without an interactive terminal may not be suitable for an interactive session.
## 5. An expression is rejected
Check:
- Expression syntax and quoting.
- Whether the expression uses a predefined variable in console mode or a supplied context value in the rendering API.
- Expression length, nesting, token, and operator limits.
- Whether the expression attempts a method, class, or introspection operation disallowed by the restricted engine.
Do not work around a rejection by switching to a permissive engine or exposing arbitrary Java objects.
## 6. Rendering fails
Check:
- Template directive spelling and matching `$$if` / `$$else` / `$$endif` or `$$for` / `$$endfor` delimiters.
- Missing or unsupported context values.
- Context variable count, string length, nesting depth, and collection size.
- Expression complexity, rendered output length, execution deadline, and template iteration limits.
- Whether an interpolation appears in an unsupported HTML context.
Treat a failed render as a failed operation. Do not publish partially rendered content.
## 7. HTML output or URL is rejected
Dynamic HTML interpolation is supported only in detected text-node and quoted-attribute contexts.
Unquoted attributes, script/style content, comments, and unsupported markup positions are rejected.
URL attributes are checked for URI syntax and permitted schemes.
Do not move an interpolation into JavaScript, CSS, an event-handler attribute, or raw HTML to bypass the rejection.
Static template markup must be trusted; output encoding is not HTML sanitization.
## 8. Spring properties are not applied
Check:
- The host application imports `JexlSpringConfiguration`.
- The YAML is in the host application's active configuration location.
- Property names use the `jexl.resource` prefix and kebab-case spelling shown in the Configuration Guide.
- The host application is using Spring Boot configuration-binding dependencies compatible with the adapter.
The repository's `application.yml` is a sample configuration file. The repository itself is not a standalone Spring Boot application.
## 9. Concurrency or timeout symptoms
The renderer uses bounded execution resources.
Check `max-concurrent-evaluations`, `execution-timeout`, and the host application's request/concurrency profile.
A timeout or interruption is best-effort cancellation, not forcible termination of non-cooperative code or a hard CPU/memory quota.
Do not increase limits indiscriminately. Validate the workload and operational boundary before changing values.
## 10. Security and tenant-isolation questions
The rendering component does not authenticate users, authorize actions, resolve tenants, or provide tenant-aware data access.
The host application must establish trusted identity and tenant context and create a separate `RenderingContext` for each operation.
In-process context isolation is not a complete multi-tenant security boundary.