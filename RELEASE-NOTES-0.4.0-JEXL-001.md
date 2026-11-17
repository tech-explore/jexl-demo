# Release Notes — JEXL-001 Security Validation Baseline

**Project version:** `0.4.0`  
**Work item:** `JEXL-001 — Comprehensive Security Validation`  
**Status:** All tasks T01–T09 implemented; project owner confirmed successful `mvn clean test` execution for the delivered task increments.  
**Runtime baseline:** Java 21, Apache Commons JEXL 3.7.1

## 1. Summary

This release consolidates the JEXL-001 security-validation work for the standalone JEXL evaluation PoC. It adds a set of focused adversarial regression tests around the existing deny-by-default engine profile and a consolidated regression baseline.

The work is validation-only. It does not change the production engine configuration, add JEXL permissions or sandbox allowlists, add dependencies, or integrate the PoC with the Clinical MVP Platform.

## 2. Task completion

| Task | Scope | Evidence | Status |
|---|---|---|---|
| T01 | Review current sandbox configuration | `docs/SECURITY-CONFIGURATION-REVIEW.md` | Passed — project owner confirmed execution/package works |
| T02 | Reflection restrictions | `ReflectionRestrictionsTest.java` | Passed — project owner confirmed `mvn clean test` |
| T03 | Class resolution and construction | `ClassResolutionAndConstructionTest.java` | Passed — project owner confirmed `mvn clean test` |
| T04 | Static access restrictions | `StaticAccessRestrictionsTest.java` | Passed — project owner confirmed `mvn clean test` |
| T05 | Namespace restrictions | `NamespaceRestrictionsTest.java` | Passed — project owner confirmed `mvn clean test` |
| T06 | Object and property access restrictions | `ObjectPropertyAccessRestrictionsTest.java` | Passed — project owner confirmed `mvn clean test` |
| T07 | Collection access restrictions | `CollectionAccessRestrictionsTest.java` | Passed — project owner confirmed `mvn clean test` |
| T08 | Context object exposure restrictions | `ContextObjectExposureRestrictionsTest.java` | Passed — project owner confirmed `mvn clean test` |
| T09 | Consolidated security regression baseline | `SecurityRegressionBaselineTest.java` | Passed — project owner confirmed `mvn clean test` |

## 3. Security validation coverage

The test suite now contains focused probes for:

- Chained reflection and class metadata access from scalar values and nested data.
- Class namespace resolution and constructor expressions.
- Static Java method and field access.
- Unregistered namespaces representing system, runtime, framework, service, filesystem, and network capabilities.
- JavaBean, record, and platform-object rejection at the `RenderingContext` boundary.
- Property and indexed access against nested maps and scalar lists under the current deny-all sandbox.
- List and map indexing, lookup, methods, introspection, and chained collection access.
- Rejection of service, security, request/session, class-loader, thread, runtime, and other unsupported context objects, including recursively nested values.
- A consolidated regression check that retains supported arithmetic/comparison evaluation and representative denial behavior.

The tests intentionally recognize the JEXL denial forms observed for a given probe: parser/feature rejection, evaluation exceptions, or a `null` denial result where applicable. A probe fails if a restricted operation produces an unexpected non-null result.

## 4. Important behavior and limitations

- `RenderingContext` is the boundary for accepted input values. It rejects unsupported Java object types and validates nested structures.
- The engine retains `JexlPermissions.NONE` and `JexlSandbox(false)`; no broad `Map` or `List` accessor permissions were introduced.
- Nested map property access and list indexed access are currently denied by the deny-all sandbox. This is intentional in this validation baseline, not a claim that those structures are expression-readable.
- The successful regression suite is finite evidence for the expressions and context cases tested. It is not proof of a complete sandbox or safe execution of hostile expressions.
- Resource exhaustion, expression complexity limits, output limits, concurrency isolation, tenant isolation, Spring integration, and production operational controls remain for later work.
- In-process JEXL restrictions are not equivalent to operating-system process isolation.
- This release does not authorize production adoption and does not change the status or decisions of `NOTIF-ADR-005`.

## 5. Validation record

The project owner reported successful `mvn clean test` execution after each delivered task increment, including T09. The package preparation environment did not independently execute Maven tests. The authoritative pass confirmation for this release is the project owner's local execution.

## 6. Next work

Proceed to `JEXL-002 — Complexity and Resource Controls` after reviewing and accepting this consolidated baseline. JEXL-002 should address bounded source size, evaluation complexity/time, output size, and termination/isolation behavior without assuming that the current in-process sandbox provides resource containment.
