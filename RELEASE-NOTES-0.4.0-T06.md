# Release notes — JEXL-001-T06 (corrected)

**Project version:** 0.4.0  
**Task:** JEXL-001-T06 — Object and Property Access Restrictions  
**Status:** Corrected — execution pending

## Added and corrected

- `ObjectPropertyAccessRestrictionsTest.java` validates rejection of JavaBeans, records, and
  platform objects at the `RenderingContext` boundary.
- Tests now explicitly verify that nested map property lookup and list indexing are denied by
  the current deny-all JEXL sandbox. The previous positive assertions were inconsistent with
  the configured sandbox and have been removed.
- Non-string map keys are rejected at the context boundary.
- README and test plan document the distinction between accepting map/list data into the
  rendering context and permitting expressions to access their members.

## Unchanged

- Production JEXL engine configuration and sandbox settings.
- Maven dependencies and build configuration.
- Demo behavior and interactive expression catalog.

Run `mvn clean test` with Java 21 and Maven 3.9+ to verify this corrected package.
