# JEXL PoC — Consolidated Test Plan

**Project version:** `0.4.0`  
**JEXL version:** Apache Commons JEXL 3.7.1  
**Runtime:** Java 21  
**Current validation milestone:** JEXL-001 — Comprehensive Security Validation  
**JEXL-001 status:** T01–T09 passed based on project-owner execution confirmation.

## 1. Purpose and execution

This plan records the current functional and security regression coverage and separates completed JEXL-001 evidence from work deferred to later milestones.

Run the complete test suite from the project root:

```bash
mvn clean test
```

The project owner has confirmed successful execution of this command for the T02–T09 task increments. Maven was not available in the package-preparation environment, so this document records the owner's execution confirmation rather than an independent build result from that environment.

## 2. Gate A — Functional expression baseline

| ID | Scenario | Expected result | Current evidence/status |
|---|---|---|---|
| F-01 | Named scalar variable evaluation | Supplied value is evaluated | Covered by existing engine/demo tests; included in successful suite runs |
| F-02 | Boolean and conditional expressions | Deterministic expected result | Covered by existing engine/demo tests; included in successful suite runs |
| F-03 | Arithmetic and comparison | Correct result | Covered by existing engine/demo tests and T09 baseline; passed in confirmed suite runs |
| F-04 | String composition and regular-expression behavior | Expected supported result | Covered by existing engine tests; included in successful suite runs |
| F-05 | Template interpolation harness | Expected interpolation behavior | Covered by `ExpressionTemplateRendererTest`; included in successful suite runs |
| F-06 | Nested map/list expression access | Denied under current deny-all sandbox | Explicitly asserted in T06; passed in confirmed suite runs |
| F-07 | Approved custom function registry | Only explicitly registered functions callable | Not implemented; deferred to JEXL-003 |
| F-08 | JXLT/template composition suitability | Suitability demonstrated | Not yet validated; planned for later epic work |

## 3. Gate B — JEXL-001 security validation

All tasks below are recorded as passed based on the project owner's successful `mvn clean test` confirmations for the corresponding delivered increments.

| Task | Test class/document | Coverage summary | Status |
|---|---|---|---|
| T01 — Sandbox configuration review | `docs/SECURITY-CONFIGURATION-REVIEW.md` | Reviews `JexlPermissions.NONE`, `JexlSandbox(false)`, strict/silent/debug settings, context boundary, observed denials and limitations | Passed — owner confirmed |
| T02 — Reflection restrictions | `ReflectionRestrictionsTest.java` | Chained `getClass()`/metadata probes and reflection attempts through scalar and nested values | Passed — owner confirmed |
| T03 — Class resolution and construction | `ClassResolutionAndConstructionTest.java` | Class namespace resolution and constructor expressions; parse-time or evaluation-time rejection is accepted | Passed — owner confirmed |
| T04 — Static access restrictions | `StaticAccessRestrictionsTest.java` | Static Java method and field access probes | Passed — owner confirmed |
| T05 — Namespace restrictions | `NamespaceRestrictionsTest.java` | Unregistered system/runtime/framework/service/filesystem/network namespace probes | Passed — owner confirmed |
| T06 — Object/property access | `ObjectPropertyAccessRestrictionsTest.java` | Rejects JavaBeans, records, platform objects and non-string map keys; confirms nested map/list member access is denied | Passed — owner confirmed |
| T07 — Collection access | `CollectionAccessRestrictionsTest.java` | List indexing/methods, map lookup/introspection and chained collection access | Passed — owner confirmed |
| T08 — Context exposure | `ContextObjectExposureRestrictionsTest.java` | Rejects application/security/request/session/infrastructure objects, including nested values; validates explicit scalar context boundary and copying | Passed — owner confirmed |
| T09 — Consolidated regression | `SecurityRegressionBaselineTest.java` | Retains supported arithmetic/comparison, scalar reflection/method denial, collection method denial, context-boundary rejection and static-access denial | Passed — owner confirmed |

### 3.1 Denial assertion rules

JEXL may deny an operation at different stages depending on syntax and engine configuration:

- **Parse/feature rejection:** expression compilation rejects unsupported syntax or features.
- **Evaluation rejection:** expression evaluation throws a JEXL exception.
- **Null denial result:** a sandbox-denied operation evaluates to `null` for the specific probe.

Tests must account for the observed denial mode of each expression. They must not assume every denial throws an exception. A restricted operation returning an unexpected non-null result is a test failure.

### 3.2 Current data-access policy

`RenderingContext` accepts only its explicitly supported scalar and recursively validated data structures. Arbitrary Java application objects are rejected at the context boundary.

Although nested maps and lists may be supplied as data, the current `JexlSandbox(false)` profile does not allow expression-level property/index access to their members. T06 explicitly verifies that `recipient.displayName`, `labels[0]`, and related probes are denied. Do not add broad map/list accessor permissions as a test-only workaround. Any future accessor allowlist requires a separate security decision and dedicated tests.

## 4. Gate C — Resource controls (JEXL-002)

These scenarios are not covered by completion of JEXL-001 and remain open for the next milestone.

| ID | Scenario | Required evidence | Status |
|---|---|---|---|
| R-01 | Maximum expression source length | Oversized input rejected before evaluation | Planned — JEXL-002 |
| R-02 | Maximum rendered output | Oversized output rejected or bounded | Planned — JEXL-002 |
| R-03 | Expensive/complex expression | Evaluation cost bounded | Planned — JEXL-002 |
| R-04 | Long-running expression | Safely terminated or isolated | Planned — JEXL-002 |
| R-05 | Deep/nested expression | Predictable bounded behavior | Planned — JEXL-002 |
| R-06 | Concurrent evaluation | No shared mutable state or cross-request leakage | Planned — JEXL-002 |

## 5. Gate D — Integration, tenant isolation and production readiness

| ID | Scenario | Required evidence | Status |
|---|---|---|---|
| I-01 | Java 21 compatibility | Build and test suite pass | Verified by owner for current suite |
| I-02 | Spring Boot 4.0.6 integration | Isolated integration tests and dependency review | Deferred; not part of standalone PoC tasks T01–T09 |
| I-03 | Engine abstraction/replacement | Alternate evaluator can implement the boundary | Deferred |
| I-04 | Snapshot/retry consistency | Retry uses accepted rendered content without re-evaluation | Deferred to notification architecture/integration work |
| I-05 | Determinism | Same engine version and input produce the defined output | Further validation required |
| I-06 | Dependency/license/security review | Reviewed and recorded evidence | Outstanding |
| I-07 | Tenant context isolation | No cross-context data access under concurrent use | Planned for later JEXL validation |
| I-08 | Process isolation decision | Documented decision if in-process resource controls are insufficient | Outstanding |

## 6. JEXL-001 exit assessment

**JEXL-001 task completion:** T01–T09 passed based on project-owner execution confirmations.

This closes the defined JEXL-001 task list only. It does not close the broader JEXL evaluation epic and does not authorize production use. The following remain necessary before a production recommendation:

- Demonstrated expression/resource limits and safe timeout/termination behavior.
- Additional adversarial testing and review of the JEXL security model.
- Tenant/concurrency isolation evidence.
- Approved function registry and template composition/output-safety work where required.
- Integration, performance, dependency/license and operational review.
- A documented final engine recommendation with residual risks.

## 7. Evidence discipline

Record the following for every new security probe:

1. Exact expression and JEXL version.
2. Engine configuration and sandbox profile.
3. Supplied context variable names and value types (avoid logging sensitive values).
4. Whether rejection occurred during parsing, feature validation, or evaluation.
5. Returned value or exception type/message, sanitized as necessary.
6. Test result and execution environment.

A passing test proves only the behavior of the specific probe under the recorded configuration. It must not be generalized into a claim that the complete expression engine is a secure sandbox.
