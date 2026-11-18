# Release Notes — JEXL-002-T01

**Project:** JEXL Demo  
**Baseline version:** 0.4.0  
**Target release:** 0.5.0  
**Task:** Resource-control configuration and limits

## Added

- Added immutable `ResourceControlConfig` with validated positive limits and a positive execution timeout.
- Defined provisional defaults for expression length, context variable count, context nesting depth, collection entries, rendered output length and execution deadline.
- Added unit tests for default values and invalid configuration rejection.
- Added `docs/RESOURCE-CONTROL-DESIGN.md` describing the configuration contract, enforcement ownership, timeout caveats and process-isolation boundary.

## Important status distinction

T01 defines the configuration contract only. The limits are **not yet enforced** by the expression pipeline. Enforcement is assigned to JEXL-002-T02 through T05. The 250 ms timeout is a provisional target, not a hard in-process termination guarantee.

## Unchanged

- Project version remains `0.4.0` during incremental task development.
- Java 21 and Apache Commons JEXL 3.7.1 remain unchanged.
- JEXL-001 security configuration and tests remain unchanged.
- No new dependencies or application integrations were introduced.

## Verification

The task includes `ResourceControlConfigTest`. Maven execution must be performed and confirmed by the project owner before T01 is marked verified. ZIP integrity is checked separately from Maven test execution.
