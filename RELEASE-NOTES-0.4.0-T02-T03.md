# JEXL 0.4.0 — T02 and T03 test additions

Baseline: uploaded `jexl-expression-demo-0.4.0-task01` project.

## Included

- JEXL-001-T02: `ReflectionRestrictionsTest.java`
- JEXL-001-T03: `ClassResolutionAndConstructionTest.java` (same test source as the previously supplied T03 patch)
- Updated `docs/TEST-PLAN.md` and `README.md`

## Deliberately unchanged

- `RestrictedJexlEngine` production configuration
- Dependencies and Maven configuration
- Demo and rendering implementation

## Verification

Not executed during package preparation. Run `mvn clean test` using Java 21 and Maven 3.9+.
The new tests are finite probes, not a complete sandbox certification.
