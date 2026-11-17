# Release notes — JEXL-001-T09

## Consolidated security regression suite

- Added `SecurityRegressionBaselineTest` to exercise core functional and security invariants in one focused class.
- Retained all detailed T02–T08 adversarial test classes; the consolidated test is additive.
- Updated README and test plan with T08 owner-confirmed verification and T09 execution-pending status.
- No production engine configuration, dependencies, Maven configuration, or allowlists changed.

## Verification

ZIP integrity can be checked independently. Run `mvn clean test` with Java 21 and Maven 3.9+ to verify T09. Passing the finite test suite is not complete sandbox certification or production approval.
