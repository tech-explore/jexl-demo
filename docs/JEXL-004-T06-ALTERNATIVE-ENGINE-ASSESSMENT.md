# JEXL-004-T06 — Alternative Template Composition Engine Evaluation
**Document ID:** JEXL-004-T06
**Version:** 1.0
**Status:** ACCEPTED — NO ENGINE REPLACEMENT REQUIRED
**Module:** Standalone JEXL Expression Demo
**Baseline:** JEXL-004 T05 — Archive 0.8.10
**Maven Version:** 0.8.0
---
## 1. Purpose
This document evaluates whether an alternative template composition engine is required for the JEXL Expression Demo.
The evaluation considers Apache Commons JEXL/JXLT and Pebble as potential template composition technologies.
The objective is to determine whether an alternative engine provides sufficient technical or operational benefits to justify introducing another dependency and potentially another expression language.
Apache Commons JEXL remains the approved expression evaluation engine.
## 2. Current Implementation
The current implementation provides controlled template composition using JEXL expressions and a dedicated rendering mechanism.
Supported capabilities include:
- Static text.
- Variable interpolation.
- Multiple expressions in a template.
- Conditional sections.
- Nested conditional sections.
- Simple list iteration.
- Nested list iteration.
- Empty and missing collection handling.
- Aggregate iteration limits.
- Deterministic rendering.
- Rendering context isolation.
- Output-size restrictions.
- Bounded execution and deadlines.
The implementation uses a controlled template representation and scoped rendering contexts.
Template directives are not delegated to an unrestricted external template execution environment.
## 3. Evaluation Candidates
### 3.1 Apache Commons JEXL/JXLT
JEXL remains the primary expression evaluation technology.
JXLT provides template-oriented functionality, including expression interpolation and script directives.
The current implementation uses controlled rendering around the restricted JEXL evaluator rather than relying on unrestricted JXLT directive execution.
### 3.2 Pebble
Pebble is an alternative Java template engine.
It provides:
- Variable interpolation.
- Conditional sections.
- Iteration.
- Nested template structures.
- Template inheritance.
- Filters and functions.
- Template caching.
- Strict variable handling.
Pebble has its own expression language and execution semantics.
Integrating it with JEXL would require an explicit integration boundary rather than assuming that Pebble automatically inherits JEXL security restrictions.
## 4. Comparative Evaluation
| Evaluation criterion | Controlled JEXL renderer | Pebble |
| --- | --- | --- |
| Static text | Supported | Supported |
| Variable interpolation | Supported | Supported |
| Conditional sections | Supported | Supported |
| Nested conditions | Supported | Supported |
| Simple iteration | Supported | Supported |
| Nested iteration | Supported | Supported |
| Aggregate iteration limits | Implemented | Requires integration |
| Restricted JEXL evaluation | Native | Requires custom integration |
| Existing JEXL sandbox | Preserved | Not automatically inherited |
| Context isolation | Implemented | Requires integration |
| Bounded execution | Existing execution infrastructure | Requires integration |
| Bounded output | Implemented | Requires integration |
| Deterministic rendering | Tested | Requires separate validation |
| Migration impact | None | Significant |
| Additional expression language | No | Yes |
## 5. Security Evaluation
The most important architectural consideration is that introducing Pebble must not weaken the existing expression security model.
The current implementation establishes:
- JEXL permissions restricted through the existing engine configuration.
- Sandbox-based access restrictions.
- Validation of embedded expressions.
- Restricted access to application objects.
- Collection and nesting limits.
- Bounded execution concurrency.
- Execution deadlines.
- Output-size enforcement.
- Context isolation.
Pebble does not automatically inherit these controls.
A Pebble integration would require evaluation of:
1. Whether Pebble expressions can be delegated exclusively to the restricted JEXL engine.
2. Whether Pebble functions and filters can be restricted.
3. Whether method and property access can be prevented from bypassing the JEXL sandbox.
4. Whether includes, imports and template inheritance can be restricted.
5. Whether nested loops can be bounded by the same aggregate iteration counter.
6. Whether template execution can use the existing bounded execution infrastructure.
7. Whether rendered output can be constrained by the existing bounded writer.
8. Whether context mutation can be prevented.
This would introduce additional security and maintenance responsibilities.
## 6. Operational and Maintenance Evaluation
Introducing Pebble would create a second template processing technology.
Potential consequences include:
- Additional dependencies.
- Additional configuration.
- A second expression-language model.
- Additional security tests.
- Additional resource-control integration.
- Additional documentation.
- More complicated troubleshooting.
- Potential differences in null and missing-variable semantics.
- Additional migration and compatibility considerations.
The current renderer already satisfies the functional requirements established by JEXL-004.
The additional operational complexity is therefore not justified by the current MVP scope.
## 7. Decision
**Decision: Retain the existing controlled JEXL-based template renderer.**
Pebble will not be introduced into the current project.
The existing rendering implementation remains the approved composition mechanism.
JEXL remains the sole expression evaluation technology.
This decision does not prohibit future evaluation of alternative engines if new requirements demonstrate a material limitation in the existing implementation.
## 8. Consequences
### 8.1 Positive consequences
- No additional template-engine dependency.
- No second expression language.
- Existing sandbox configuration remains authoritative.
- Existing resource-control infrastructure is preserved.
- Existing rendering contracts remain stable.
- No migration is required.
- Existing regression tests remain applicable.
### 8.2 Accepted limitations
The controlled renderer requires explicit maintenance when new template constructs are introduced.
New directives must be:
- Added to the supported template grammar.
- Validated before execution.
- Implemented through controlled rendering.
- Subject to expression, nesting and iteration limits.
- Covered by security and regression tests.
The implementation must not silently introduce unrestricted template-engine functionality.
## 9. Future Re-evaluation Criteria
An alternative engine may be reconsidered if one or more of the following requirements emerge:
- Template inheritance becomes a significant requirement.
- Complex reusable template layouts become necessary.
- Template authors require a broader standard template language.
- The controlled renderer becomes disproportionately complex.
- A compelling operational requirement cannot be implemented safely using the existing renderer.
Any future proposal must demonstrate compatibility with the approved JEXL security and resource-control architecture.
## 10. Architecture Validation
| # | Validation item | Result |
| --- | --- | --- |
| 1 | Existing renderer supports required MVP constructs | Accepted |
| 2 | Pebble capabilities evaluated | Accepted |
| 3 | JEXL remains the expression evaluator | Accepted |
| 4 | Security implications considered | Accepted |
| 5 | Resource-control implications considered | Accepted |
| 6 | Migration impact evaluated | Accepted |
| 7 | Alternative engine justified by current requirements | No |
| 8 | Engine replacement required | No |
## 11. Approval
**Status: ACCEPTED — NO ENGINE REPLACEMENT REQUIRED**
The controlled JEXL-based renderer remains the approved implementation.
JEXL-004 T06 is complete.
---
**End of JEXL-004-T06 — Alternative Template Composition Engine Evaluation**