# Release notes — JEXL-001-T08

## Context object exposure restrictions

- Added `ContextObjectExposureRestrictionsTest`.
- Added rejection probes for application services, security principal/authentication objects,
  request/session-like objects, class loaders, threads, and runtime objects.
- Added recursive nested map/list rejection probes.
- Added checks for explicitly supplied scalar context values, absent infrastructure variables,
  and defensive copying of accepted input values.
- Updated README and test plan; T07 is recorded as passed based on project-owner confirmation.

No production engine configuration, dependencies, Maven configuration, or allowlists were changed.

Execution status: pending project-owner execution of `mvn clean test`.
