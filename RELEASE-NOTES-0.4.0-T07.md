# Release notes — JEXL-001-T07

**Project version:** 0.4.0  
**Task:** JEXL-001-T07 — Collection Access Restrictions
**Status:** Implemented; Maven execution pending

## Changes

- Added `CollectionAccessRestrictionsTest` covering list indexing and methods, map lookup and introspection, and chained collection access.
- Updated README and test plan with T06 owner-confirmed pass status and T07 execution-pending status.
- Kept the deny-all sandbox, production engine configuration, dependencies, and Maven configuration unchanged.

## Verification

- ZIP integrity is checked when packaging.
- Maven tests have not been executed as part of this package preparation.
- Run `mvn clean test` with Java 21 and Maven 3.9+ and report the result.

These finite regression probes are not a complete security certification.
