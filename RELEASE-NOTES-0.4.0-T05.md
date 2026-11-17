# Release notes — JEXL-001-T05

## Namespace restrictions

- Added `NamespaceRestrictionsTest` for unregistered namespace invocation attempts.
- Covered system, runtime, Spring, service, filesystem, and network capability names.
- Tests treat parse-time/evaluation-time JEXL rejection or null denial as acceptable.
- Any non-null result fails the test.
- No production engine configuration, dependency, or Maven configuration changed.

## Verification status

Tests are implemented but have not been executed in the delivery environment. Run `mvn clean test` locally.
