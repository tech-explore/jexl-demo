# JEXL-004-T01 — JXLT Capability Assessment and Decision

**Project:** Standalone JEXL Expression Demo  
**Baseline:** 0.7.1  
**Target:** 0.8.0  
**Dependency:** Apache Commons JEXL 3.7.1  
**Decision:** APPROVED — use the JXLT API backed by the existing restricted JEXL engine

## 1. Purpose

This assessment evaluates whether Apache Commons JEXL Template (JXLT) can provide the static-text and dynamic-expression composition, conditional sections, iteration, and nested sections required by JEXL-004. It also identifies the security and resource-control work required before enabling template directives.

## 2. Capability assessment

| Requirement | JXLT capability | JEXL-004 treatment |
|---|---|---|
| Static text | Template text is emitted as output | Supported in T02 |
| Variable interpolation | Unified expressions such as `${name}` | Supported in T02 |
| Multiple expressions | Multiple interpolations can occur in one template | Supported in T02 |
| Conditional sections | Script directives support `if`/`else` blocks | T03 |
| Nested conditions | Script blocks can be nested | T03 |
| List iteration | Script directives support `for` loops | T04 |
| Nested iteration | Nested script blocks can be composed | T04, with cumulative work controls |
| Missing variables | Governed by the configured JEXL strict behavior | Define and test explicit predictable failure behavior |
| Invalid expressions/directives | Detected during template compilation or evaluation | Convert compile failures to safe structured validation diagnostics; retain safe runtime failure behavior |
| Deterministic output | Achievable for the same template and immutable input data when expressions are deterministic | T05 |
| External template resources | Not needed for this demo | No include/import/resource resolver is exposed |

JXLT has two relevant abstractions: `JxltEngine.Expression` for text mixed with expressions, and `JxltEngine.Template` for text documents with embedded script lines. In a template, lines beginning with the default `$$` prefix are interpreted as JEXL script; other lines are treated as unified expressions and text.

## 3. Security assessment

JXLT is a template layer over the JEXL engine, not a separate sandbox. The implementation must create it from the already configured `JexlEngine`; it must not create a default or independently configured engine. The existing `JexlPermissions.NONE`, `JexlSandbox(false)`, strict mode, and silent-mode settings remain the security baseline.

Template directives introduce script execution, including control flow and assignment semantics. Consequently:

- Directive support is introduced in separate tasks and tested against the restricted engine.
- The template API must not expose a live engine, class loader, namespace, file resolver, network resolver, or arbitrary application object.
- `RenderingContext` remains the only caller-data boundary and continues to reject arbitrary Java objects.
- Caller-provided maps and collections must not be mutated by rendering.
- Expression source, context values, rendered content, and sensitive exception details must not be written to operational logs.
- A successful finite regression suite is not a proof of complete sandboxing or safe execution of hostile templates.

## 4. Resource-control assessment

The existing expression controls do not automatically establish a total template-work bound. In particular, nested loops can multiply expression execution. JEXL-004 therefore applies these controls:

1. Reject template source exceeding the configured source-length limit.
2. Apply the existing bounded executor and caller deadline to the complete render operation.
3. Enforce the configured rendered-output maximum during writing, not only after constructing the complete result.
4. Enforce per-collection and cumulative iteration bounds before enabling loops in T04.
5. Treat cancellation as best-effort interruption only. A non-cooperative evaluation may continue occupying a worker; bounded capacity must fail closed.

The in-process executor does not provide hard CPU or heap isolation. The existing JEXL-002 execution-safety report remains applicable.

## 5. Unsupported or deliberately deferred constructs

The JEXL-004 MVP does not require external includes/imports, template inheritance, macros, arbitrary resource loading, or access to application services. These are not introduced. T02 initially accepts static text and `${...}` interpolation only; `$$` script directives are rejected until T03/T04 add their dedicated validation and resource controls.

## 6. Alternatives

Pebble was retained as a fallback candidate only. JXLT already provides the required composition primitives while reusing the project's existing JEXL engine and dependency. No evidence from this assessment requires replacing JEXL or adding a second expression language. Reconsider Pebble only if JXLT cannot satisfy a stated acceptance criterion after implementation and testing.

## 7. Decision

**Use JXLT 3.7.1 backed by the existing restricted JEXL engine. Do not introduce Pebble for JEXL-004.** Implement interpolation first, then conditional directives, then bounded iteration, followed by deterministic-rendering and immutability verification.

This is a PoC implementation decision, not production adoption or a claim that in-process JEXL is safe for hostile templates.

## 8. Official references

- [Apache Commons JEXL 3.7.1 API — package overview and JXLT usage](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/package-summary.html)
- [JxltEngine.Template API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/JxltEngine.Template.html)
- [JxltEngine API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/JxltEngine.html)
- [JEXL 3.7.1 release notes](https://commons.apache.org/proper/commons-jexl/changes.html)
- [JexlPermissions API](https://commons.apache.org/proper/commons-jexl/apidocs/org/apache/commons/jexl3/introspection/JexlPermissions.html)
