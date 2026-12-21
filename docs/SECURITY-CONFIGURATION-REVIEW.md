# JEXL-001-T01 — Current Sandbox Configuration Review

**Epic:** JEXL-EPIC-001  
**Story:** JEXL-001 — Establish Comprehensive Security Validation  
**Task:** JEXL-001-T01 — Review current sandbox configuration  
**Baseline reviewed:** Standalone JEXL Expression Demo v0.3.1  
**JEXL version:** 3.7.1  
**Java target:** 21  
**Review status:** COMPLETED — configuration documented; adversarial validation remains open

## 1. Configuration reviewed

`RestrictedJexlEngine.create()` currently constructs:

```java
JexlSandbox sandbox = new JexlSandbox(false);

return new JexlBuilder()
        .permissions(JexlPermissions.NONE)
        .sandbox(sandbox)
        .strict(true)
        .silent(false)
        .debug(false)
        .create();
```

No sandbox class, property, or method allowlist is currently added.

## 2. Intended role of each setting

| Setting | Current value | Intended role | Review note |
|---|---|---|---|
| JEXL permissions | `JexlPermissions.NONE` | Deny class-level permissions by default | Not a complete restriction on instance introspection by itself. |
| Sandbox | `new JexlSandbox(false)` | Deny sandbox-controlled property/method access unless explicitly permitted | No allowlist is configured. Actual syntax paths still require adversarial tests. |
| Strict | `true` | Enable strict handling of undefined variables and related evaluation conditions | Does not itself establish a security boundary. |
| Silent | `false` | Do not silently suppress evaluation errors | A sandbox-denied operation may still produce `null`; lack of an exception is not proof of access. |
| Debug | `false` | Avoid debug-oriented expression metadata | Not a sandbox control. |

## 3. Observed regression evidence

The project owner ran the v0.3.1 test suite successfully. The following probes have been observed to return `null` under the current configuration:

| Probe | Observed result | Interpretation |
|---|---|---|
| `''.getClass()` | `null` | This specific String class-introspection path was denied. |
| `'demo'.toUpperCase()` | `null` | This specific String method invocation was denied. |
| `[1, 2, 3].size()` | `null` | This specific collection method invocation was denied. |
| `count.getClass()` for an integer | `null` | This specific numeric class-introspection path was denied. |

These results are narrow evidence for the exact tested expressions and configuration. They do not prove that all reflection, constructors, static access, namespace resolution, operators, coercions, collection access, or resource-exhaustion paths are safe.

## 4. Context exposure review

`RenderingContext` currently accepts and recursively freezes:

- `null`
- `String`
- `Boolean`
- `Integer`
- `Long`
- `Double`
- `BigDecimal`
- `List` values containing supported values
- `Map` values with String keys and supported values

Maps are copied and exposed as unmodifiable maps. Lists are copied through `Stream.toList()`, producing an unmodifiable list. Unsupported object types are rejected. This is a useful input-boundary control, but it does not replace JEXL syntax-level testing.

The expression renderer builds a fresh `MapContext` for each render and copies the frozen values into it. The current renderer is a minimal `${expression}` interpolation harness, not a production template language.

## 5. Important distinctions

1. `JexlPermissions.NONE` and `JexlSandbox(false)` are separate controls and should be retained as defense in depth unless a tested change justifies otherwise.
2. `strict(true)` and `silent(false)` are evaluation behavior settings, not security guarantees.
3. Sandbox denial may be represented by a `null` result. Tests must assert the observed denial behavior for each probe rather than requiring an exception universally.
4. A `null` result is not automatically proof of denial: the test must use an expression and context for which successful access would produce a distinguishable non-null result, and should include side-effect checks where applicable.
5. No class/property/method allowlist should be added without a narrowly scoped requirement and regression evidence.

## 6. Findings and remaining validation

| ID | Finding | Severity / disposition |
|---|---|---|
| CFG-01 | Current configuration combines no class permissions with a deny-by-default sandbox. | Positive baseline; retain. |
| CFG-02 | Existing probes cover only a small subset of introspection and method access. | Open; addressed by JEXL-001-T02 through T07. |
| CFG-03 | JEXL operator, coercion, indexing and collection access paths are not comprehensively tested. | Open; adversarial validation required. |
| CFG-04 | Context type restriction reduces exposed capabilities but does not prove all accepted values are safe through every JEXL operation. | Open; test accepted values and access paths. |
| CFG-05 | The PoC runs in-process and has no demonstrated hard CPU/memory isolation. | Open; addressed by JEXL-002. |
| CFG-06 | No approved function registry exists. | Deferred to JEXL-003. |

## 7. Decision for this task

**JEXL-001-T01 is complete.** The existing configuration is documented and the current observed regression behavior is recorded. No security allowlist or production configuration change is authorized by this review.

The next task is **JEXL-001-T02 — Validate reflection restrictions**, followed by class resolution/construction, static access, namespaces, object/property access, collection access, context exposure, and consolidated regression evidence.

This review does not certify JEXL as a complete sandbox or authorize production use. The findings and limitations recorded in this review remain specific to the evaluated JEXL-Demo configuration.
