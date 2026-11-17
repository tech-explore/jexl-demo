# Release notes — JEXL-001 T02–T04

Project version remains `0.4.0`.

## Included

- T02: reflection restriction probes for chained reflection, class metadata, and reflection through collections.
- T03: class resolution and object construction probes.
- T04: static method invocation and static field access probes.
- README and test-plan updates describing scope and execution status.

## Compatibility and scope

- No production engine configuration changed.
- No dependency or Maven configuration changed.
- Existing T01 configuration review and v0.3.1 baseline sources are retained.
- Tests compile expressions before evaluation; denial is accepted as either a `null` result or a JEXL evaluation exception. Parser failures are not treated as successful denial.

## Verification

The archive structure is checked when packaged. Maven tests must be run in the user's Java 21/Maven environment using `mvn clean test`. No test-pass claim is made by these release notes.
