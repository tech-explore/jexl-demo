# Suggested Git commit message

```text
test(jexl): complete JEXL-001 security validation baseline

- document the deny-by-default sandbox configuration
- add reflection, class-resolution and construction probes
- add static-access and namespace restriction tests
- validate object, property and collection access restrictions
- validate rendering-context object exposure boundaries
- add a consolidated security regression baseline
- consolidate release notes and test evidence for JEXL-001

JEXL-001 tasks T01-T09 passed in the project owner's Java 21
Maven environment. This is finite regression evidence only and
does not certify the engine as a complete sandbox or authorize
production adoption.
```
