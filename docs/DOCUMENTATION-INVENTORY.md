# JEXL-Demo Documentation Inventory and Classification

**Epic:** JEXL-DOC-001  
**Story:** JEXL-DOC-001.1 — Documentation Inventory and Classification  
**Inventory baseline:** `jexl-demo-20261209-1.zip`  
**Baseline date:** 2026-12-09  
**Status:** Inventory prepared; owner review required before DOC-001.1 acceptance

## 1. Purpose and scope

This inventory records the documentation and documentation-like evidence present in the supplied repository snapshot. It is an inventory and classification deliverable only. It does not move, delete, rename, rewrite, or otherwise modify existing repository files.

Inventory scope includes all Markdown files (73) and relevant generated benchmark evidence files (JSON/CSV) identified in `benchmark-results/`. Source code, IDE metadata, runtime logs, Maven configuration, and application configuration are not classified as documentation files, but noteworthy repository hygiene observations are recorded separately.

## 2. Inventory method and limitations

- Enumerated the ZIP archive entries and inspected the paths, sizes, leading headings, status/version/date metadata, and relevant content of Markdown files.
- Checked the archive integrity; ZIP test returned no corrupt entry.
- Identified Markdown fenced Mermaid blocks and local Markdown links. The snapshot contains 19 Mermaid fenced blocks. Four local Markdown links were detected and no missing local target was found by the basic relative-path check.
- This basic link check does not validate remote URLs, fragment/heading anchors, Mermaid rendering, commands, code examples, or whether the linked content is semantically current.
- Classification reflects the supplied snapshot, not an independently checked live working tree. Owner confirmation is required before moves or archive operations.

## 3. Classification summary

| Classification | Count | Meaning |
|---|---:|---|
| Retain as-is | 22 | Preserve current evidence/operational material in place; link it from authoritative docs where useful. |
| Update | 11 | Retain subject matter but verify and revise against current source/behaviour. |
| Consolidate | 6 | Merge non-duplicative current content into a single authoritative destination while preserving originals as history where appropriate. |
| Rewrite | 1 | Replace the primary document with a coherent current user-facing document, reusing verified content. |
| Archive | 33 | Preserve story/patch/proposal records as historical, non-authoritative material. |
| Remove | 0 | No removal is proposed in this inventory. |

**Total Markdown documents inventoried: 73.**

## 4. File-by-file inventory

| # | Current repository path | Classification | Proposed treatment / target mapping |
|---:|---|---|---|
| 1 | `README.md` | **Update** | Root README; DOC-001.3. Retain project overview, prerequisites and quick start; remove patch-application instructions from primary navigation. |
| 2 | `RELEASE-NOTES.md` | **Update** | Root release history; DOC-001.11. Preserve all entries and append future entries at the end. |
| 3 | `README-PATCH.md` | **Archive** | Patch-application guide for the 007.4.3.3 stress-report correction; archive under JEXL-007. |
| 4 | `README-JEXL-007.4.3.4.md` | **Archive** | Story-specific patch instructions; archive under JEXL-007. |
| 5 | `README-JEXL-007.5-RV06-PERIODIC-SAMPLING-FOLLOW-UP.md` | **Archive** | Story-specific follow-up instructions; archive under JEXL-007. |
| 6 | `README-JEXL-007.5-STEP-1.md` | **Archive** | Story-specific implementation instructions; archive under JEXL-007. |
| 7 | `README-JEXL-007.5.md` | **Archive** | Story-specific patch/readme instructions; archive under JEXL-007. |
| 8 | `README-JEXL-007.6.md` | **Archive** | Story-specific acceptance/patch guide; archive under JEXL-007. |
| 9 | `README-JEXL-008.md` | **Archive** | Story-specific evaluation patch instructions; archive under JEXL-008. |
| 10 | `JEXL-007.4.3.4-METRICS-AND-REPORTING.md` | **Archive** | Story-level implementation and reporting record; preserve as development evidence under JEXL-007. |
| 11 | `benchmark-results/integration-load/analysis/README.md` | **Retain as-is** | Operational instructions for benchmark analysis; retain beside the analysis artifacts or link from developer testing guidance. |
| 12 | `benchmark-results/integration-load/analysis/baseline-analysis-template.md` | **Retain as-is** | Reusable baseline-analysis template; retain with benchmark analysis artifacts and reference from developer/testing documentation. |
| 13 | `benchmark-results/integration-load/runs/20261201T213842Z-7531eb25/summary.md` | **Retain as-is** | Generated run evidence; retain in its run directory. Not primary product documentation. |
| 14 | `benchmark-results/integration-load/runs/20261201T214005Z-45d2de80/summary.md` | **Retain as-is** | Generated run evidence; retain in its run directory. Not primary product documentation. |
| 15 | `benchmark-results/integration-load/runs/20261202T112855Z-6173d65c/summary.md` | **Retain as-is** | Generated run evidence; retain in its run directory. Not primary product documentation. |
| 16 | `benchmark-results/integration-load/runs/20261202T113552Z-1739f5fe/summary.md` | **Retain as-is** | Failed generated run evidence; retain unchanged for traceability. |
| 17 | `benchmark-results/integration-load/runs/20261202T113709Z-4456abca/summary.md` | **Retain as-is** | Failed generated run evidence; retain unchanged for traceability. |
| 18 | `benchmark-results/integration-load/runs/20261202T113807Z-58469203/summary.md` | **Retain as-is** | Failed generated run evidence; retain unchanged for traceability. |
| 19 | `benchmark-results/integration-load/runs/20261202T113910Z-0f322adc/summary.md` | **Retain as-is** | Failed generated run evidence; retain unchanged for traceability. |
| 20 | `benchmark-results/integration-load/runs/20261202T185628Z-03d88de5/summary.md` | **Retain as-is** | Generated single-thread workload evidence; retain in its run directory. |
| 21 | `benchmark-results/integration-load/runs/20261202T200343Z-de0a7153/summary.md` | **Retain as-is** | Generated single-thread workload evidence; retain in its run directory. |
| 22 | `benchmark-results/integration-load/runs/20261202T202717Z-bbb4a32b/summary.md` | **Retain as-is** | Generated single-thread workload evidence; retain in its run directory. |
| 23 | `benchmark-results/integration-load/runs/20261202T203740Z-07976250/summary.md` | **Retain as-is** | Generated single-thread workload evidence; retain in its run directory. |
| 24 | `benchmark-results/integration-load/runs/20261202T203915Z-097a72ec/summary.md` | **Retain as-is** | Generated single-thread workload evidence; retain in its run directory. |
| 25 | `benchmark-results/integration-load/runs/20261207T212840Z-b983c470/summary.md` | **Retain as-is** | Generated concurrent workload evidence; retain in its run directory. |
| 26 | `benchmark-results/integration-load/runs/20261208T080801Z-731ff8b6/summary.md` | **Retain as-is** | Failed historical concurrent workload evidence; retain unchanged. |
| 27 | `benchmark-results/integration-load/runs/20261208T093456Z-d4a84fa7/summary.md` | **Retain as-is** | Historical successful concurrent workload evidence; retain unchanged. |
| 28 | `benchmark-results/integration-load/runs/20261208T152423Z-b0f02fd5/stress-summary.md` | **Retain as-is** | Generated stress-phase evidence; retain with its run artifacts. |
| 29 | `benchmark-results/integration-load/runs/20261208T152423Z-b0f02fd5/summary.md` | **Retain as-is** | Generated concurrent workload evidence; retain with its run artifacts. |
| 30 | `benchmark-results/integration-load/runs/20261208T152522Z-1306c238/stress-summary.md` | **Retain as-is** | Historical stress-run evidence; retain unchanged, including any report-format issue. |
| 31 | `benchmark-results/integration-load/runs/20261209T132710Z-ff5938f9/summary.md` | **Retain as-is** | Latest accepted concurrent workload evidence for JEXL-007.4.3.3; retain unchanged. |
| 32 | `benchmark-results/resource-scalability/JEXL-007.5-RV06-EVIDENCE-REPORT.md` | **Retain as-is** | Evidence report; preserve as work-item evidence and cross-reference from technical resource-control documentation. |
| 33 | `docs/DEMO-GUIDE.md` | **Consolidate** | Overlaps USER-MANUAL.md. Consolidate useful demo walkthrough material into docs/user/USER-MANUAL.md or a linked quick-start; retain original in JEXL-004 archive only if superseded. |
| 34 | `docs/EXECUTION-MODEL.md` | **Update** | Current architecture subject; authoritative destination docs/architecture/EXECUTION-MODEL.md. |
| 35 | `docs/EXECUTION-SAFETY-REPORT.md` | **Consolidate** | Historical JEXL-002 report with resource-control and execution-safety material; preserve as historical evidence, extract current facts into architecture/EXECUTION-MODEL.md and technical/RESOURCE-CONTROLS.md. |
| 36 | `docs/EXPRESSION-LANGUAGE-GLOSSARY.md` | **Update** | Living glossary; move to docs/reference/EXPRESSION-LANGUAGE-GLOSSARY.md and reconcile terminology with current implementation. |
| 37 | `docs/JEXL-004-JXLT-ASSESSMENT.md` | **Archive** | Completed story assessment; archive under JEXL-004. |
| 38 | `docs/JEXL-004-T06-ALTERNATIVE-ENGINE-ASSESSMENT.md` | **Archive** | Completed alternative-engine assessment; archive under JEXL-004. |
| 39 | `docs/JEXL-005-T01-Supported-Content-Formats-and-Output-Safety-Policy.md` | **Consolidate** | Historical policy contains current-relevant output-safety rules; preserve original under JEXL-005 and extract verified current rules into docs/technical/OUTPUT-SAFETY.md. |
| 40 | `docs/JEXL-007-ARCHITECTURE-TO-IMPLEMENTATION-VERIFICATION-CHECKLIST.md` | **Archive** | Story acceptance checklist/evidence; archive under JEXL-007. |
| 41 | `docs/JEXL-007.2-Dependency-Injection-and-Configuration-Design.md` | **Update** | Current component/configuration design input; consolidate verified state into docs/architecture/COMPONENT-DESIGN.md and docs/user/CONFIGURATION-GUIDE.md. |
| 42 | `docs/JEXL-007.3-CONCURRENT-EXECUTION-TEST-DESIGN.md` | **Archive** | Story-specific test design; archive under JEXL-007 and summarize relevant maintained tests in developer/TESTING-STRATEGY.md. |
| 43 | `docs/JEXL-007.4-PERFORMANCE-BENCHMARKING-STRATEGY.md` | **Update** | Main strategy candidate; verify approval/status and current commands, then consolidate into docs/developer/TESTING-STRATEGY.md. |
| 44 | `docs/JEXL-007.4.3-INTEGRATION-LOAD-HARNESS-SPECIFICATION.md` | **Archive** | Work-item specification and acceptance record; preserve under JEXL-007; link from developer/TESTING-STRATEGY.md. |
| 45 | `docs/JEXL-007.4.3.2-SINGLE-THREAD-WORKLOAD-DESIGN.md` | **Archive** | Work-item-specific workload design; archive under JEXL-007. |
| 46 | `docs/JEXL-007.4.3.3-CONCURRENT-WORKLOAD-DESIGN.md` | **Archive** | Work-item-specific workload design; archive under JEXL-007. |
| 47 | `docs/JEXL-007.4.3.3-EXECUTOR-AND-REPORTING-CORRECTIONS.md` | **Archive** | Correction and owner-verification record; archive under JEXL-007. |
| 48 | `docs/JEXL-007.4.3.5-BASELINE-EXECUTION-AND-ANALYSIS.md` | **Archive** | Baseline procedure and analysis record; archive under JEXL-007 while retaining benchmark artifacts in benchmark-results. |
| 49 | `docs/JEXL-007.4.3.5-RELEASE-NOTES-ENTRY.md` | **Archive** | Story-specific release-note staging entry; preserve with JEXL-007 history after confirming it is represented in root release notes. |
| 50 | `docs/JEXL-007.5-BOUNDED-COMPLETION-RELEASE-NOTES.md` | **Archive** | Story-specific release-note staging/evidence; archive under JEXL-007. |
| 51 | `docs/JEXL-007.5-IMPLEMENTATION-STEP-1.md` | **Archive** | Story-specific implementation record; archive under JEXL-007. |
| 52 | `docs/JEXL-007.5-RELEASE-NOTES-ENTRY.md` | **Archive** | Story-specific release-note staging entry; archive under JEXL-007 after checking root release-note inclusion. |
| 53 | `docs/JEXL-007.5-RESOURCE-AND-SCALABILITY-VALIDATION.md` | **Archive** | Work-item acceptance specification/evidence; archive under JEXL-007; extract current resource contract into technical/RESOURCE-CONTROLS.md. |
| 54 | `docs/JEXL-007.5-SOURCE-TO-ACCEPTANCE-COVERAGE-MATRIX.md` | **Archive** | Traceability/acceptance evidence; archive under JEXL-007. |
| 55 | `docs/JEXL-007.6-INT-01-02-INSPECTION-REPORT.md` | **Archive** | Completed work-item inspection evidence; archive under JEXL-007. |
| 56 | `docs/JEXL-007.6-INTEGRATION-AND-REGRESSION-ACCEPTANCE.md` | **Archive** | Completed work-item acceptance plan/evidence; archive under JEXL-007. |
| 57 | `docs/JEXL-007.6-RELEASE-NOTES-ENTRY.md` | **Archive** | Story-specific release-note staging entry; archive under JEXL-007 after checking root release-note inclusion. |
| 58 | `docs/JEXL-007.6-SOURCE-TO-ACCEPTANCE-MATRIX.md` | **Archive** | Traceability/acceptance evidence; archive under JEXL-007. |
| 59 | `docs/JEXL-008-EXPRESSION-ENGINE-EVALUATION-REPORT.md` | **Archive** | Completed evaluation evidence and decision rationale; preserve under JEXL-008 and link from security/architecture documentation. |
| 60 | `docs/JEXL-008-NOTIF-ADR-005-RECOMMENDATION.md` | **Archive** | Historical recommendation prepared outside the JEXL-Demo architecture; preserve as JEXL-008 evidence, not as an approved JEXL-Demo architecture decision. |
| 61 | `docs/JEXL-008-RELEASE-NOTES-ENTRY.md` | **Archive** | Story-specific release-note staging entry; archive under JEXL-008 after checking root release-note inclusion. |
| 62 | `docs/LOGGING.md` | **Update** | Authoritative logging topic; move to docs/technical/LOGGING.md and verify actual Log4j2 configuration. |
| 63 | `docs/OUTPUT-SAFETY-REPORT.md` | **Consolidate** | Overlaps JEXL-005 output-safety policy; preserve report as evidence and consolidate current implementation rules into docs/technical/OUTPUT-SAFETY.md. |
| 64 | `docs/RESOURCE-CONTROL-DESIGN.md` | **Update** | Core current technical contract; move/update as docs/technical/RESOURCE-CONTROLS.md, distinguishing design intent from enforced implementation. |
| 65 | `docs/SECURITY-CONFIGURATION-REVIEW.md` | **Consolidate** | Historical JEXL-001 sandbox review; preserve under JEXL-001 and extract current enforcement facts into docs/architecture/SECURITY-ARCHITECTURE.md. |
| 66 | `docs/SECURITY-THREAT-MODEL.md` | **Update** | Initial threat model; update to current trust boundaries and residual risks in docs/architecture/SECURITY-ARCHITECTURE.md while retaining original baseline in archive. |
| 67 | `docs/SPRING-BOOT-INTEGRATION-ARCHITECTURE.md` | **Update** | Current Spring integration design input; consolidate into docs/architecture/COMPONENT-DESIGN.md and architecture overview. |
| 68 | `docs/TENANT-CONTEXT-ISOLATION-REPORT.md` | **Update** | Current tenant-isolation contract input; move/update as docs/technical/TENANT-ISOLATION.md. |
| 69 | `docs/TEST-PLAN.md` | **Consolidate** | Large consolidated test plan overlaps benchmark strategy and story test designs; reconcile authoritative test cases into docs/developer/TESTING-STRATEGY.md and archive superseded plan. |
| 70 | `docs/USER-MANUAL.md` | **Rewrite** | Primary user guide; rewrite into docs/user/USER-MANUAL.md, reusing verified content and separating installation/configuration/troubleshooting guides. |
| 71 | `docs/proposals/JEXL-007.4-PERFORMANCE-BENCHMARKING-STRATEGY-V0.1-proposal.md` | **Archive** | Superseded proposal; archive under JEXL-007/proposals and label non-authoritative. |
| 72 | `docs/proposals/JEXL-007.4-PERFORMANCE-BENCHMARKING-STRATEGY-V0.2-proposal.md` | **Archive** | Superseded proposal; archive under JEXL-007/proposals and label non-authoritative. |
| 73 | `docs/proposals/JEXL-007.4.3-Integration-Load-Harness-Design-and-Execution-Specification-proposal.md` | **Archive** | Proposal variant of the integration-load specification; preserve under JEXL-007/proposals and distinguish from governing specification. |

## 5. Generated benchmark and machine-readable evidence

These are not ordinary prose documentation and should not be moved into the patch archive. Preserve them in their current `benchmark-results/` hierarchy so each result remains associated with its run identifier.

- The snapshot contains 32 JSON files and 20 CSV files in benchmark evidence locations.
- Integration-load run directories contain `workload-results.json`, `report-validation.json`, `workload-summary.csv`, `resource-samples.csv`, and/or human-readable `summary.md` / `stress-summary.md` files depending on run and harness version.
- The latest JEXL-007.4.3.3 concurrent workload run is `20261209T132710Z-ff5938f9`; its summary and validation files are retained in `benchmark-results/integration-load/runs/20261209T132710Z-ff5938f9/`.
- Earlier failed runs remain historical evidence and must not be overwritten or silently removed.
- `benchmark-results/resource-scalability/JEXL-007.5-RV06-EVIDENCE-REPORT.md` is retained as work-item evidence, not treated as a general technical guide.

## 6. Duplicate, overlap, and authority findings

These are overlap candidates identified from document subjects and initial content inspection. They are not a declaration that the documents are byte-for-byte duplicates.

| Subject area | Documents involved | Finding / proposed authority |
|---|---|---|
| User guidance | `docs/USER-MANUAL.md`; `docs/DEMO-GUIDE.md`; root `README.md` | User manual and demo guide overlap. README should be a concise entry point; user manual should become the authoritative user guide. Move useful demo walkthrough material into the manual or a clearly scoped example. |
| Execution lifecycle and resource control | `docs/EXECUTION-MODEL.md`; `docs/RESOURCE-CONTROL-DESIGN.md`; `docs/EXECUTION-SAFETY-REPORT.md`; `docs/JEXL-007.5-RESOURCE-AND-SCALABILITY-VALIDATION.md` | Related but different purposes: current execution model, design contract, historical safety report, and work-item validation. Consolidate current facts into architecture execution model and technical resource controls; preserve work-item reports. |
| Output safety | `docs/JEXL-005-T01-Supported-Content-Formats-and-Output-Safety-Policy.md`; `docs/OUTPUT-SAFETY-REPORT.md` | Policy and report overlap. One current `docs/technical/OUTPUT-SAFETY.md` should own current rules; retain originals as story evidence. |
| Testing | `docs/TEST-PLAN.md`; `docs/JEXL-007.3-CONCURRENT-EXECUTION-TEST-DESIGN.md`; `docs/JEXL-007.4-PERFORMANCE-BENCHMARKING-STRATEGY.md`; JEXL-007.4.3 harness/workload specs; `docs/JEXL-007.5-RESOURCE-AND-SCALABILITY-VALIDATION.md` | Several layers of test and benchmark documentation. `docs/developer/TESTING-STRATEGY.md` should be the maintained entry point, with historical specifications archived and linked. |
| Benchmark strategy proposals | Main `docs/JEXL-007.4-PERFORMANCE-BENCHMARKING-STRATEGY.md`; `docs/proposals/*V0.1*`; `*V0.2*` | Proposal versions must be marked non-authoritative; verify main document's approval state before declaring it authoritative. |
| Security | `docs/SECURITY-THREAT-MODEL.md`; `docs/SECURITY-CONFIGURATION-REVIEW.md`; `docs/EXECUTION-SAFETY-REPORT.md`; `docs/JEXL-008-EXPRESSION-ENGINE-EVALUATION-REPORT.md` | Historical security review/evaluation material must be distinguished from current implemented security architecture and residual-risk statements. Use one current security architecture document with traceable historical references. |
| Release-note staging | `docs/JEXL-007.*-RELEASE-NOTES-ENTRY.md`; `docs/JEXL-008-RELEASE-NOTES-ENTRY.md`; `RELEASE-NOTES.md` | Story entries are staging/history artifacts. Verify whether each was incorporated before archiving; root release notes remain authoritative and append-only. |
| Story instructions | Root `README-*.md`, `README-PATCH.md`, `JEXL-007.4.3.4-METRICS-AND-REPORTING.md` | Patch/application instructions are not end-user docs. Archive by story after verifying the corresponding changes are already applied and preserving original contents. |

## 7. Missing documentation areas against the approved target structure

The following target documents/directories are absent as distinct files in the snapshot and should be created only where required by story acceptance criteria:

- `docs/user/INSTALLATION-AND-SETUP.md`
- `docs/user/CONFIGURATION-GUIDE.md`
- `docs/user/TROUBLESHOOTING.md`
- `docs/architecture/ARCHITECTURE-OVERVIEW.md`
- `docs/architecture/COMPONENT-DESIGN.md`
- `docs/architecture/SECURITY-ARCHITECTURE.md`
- `docs/architecture/diagrams/` as a dedicated diagram directory (diagrams currently appear embedded in Markdown, if any).
- `docs/technical/EXPRESSION-ENGINE.md`
- `docs/technical/RENDERING-CONTEXT.md`
- `docs/technical/TENANT-ISOLATION.md` as a target path (a source report exists under a different name).
- `docs/technical/RESOURCE-CONTROLS.md` as a target path.
- `docs/technical/OUTPUT-SAFETY.md` as a target path.
- `docs/technical/LOGGING.md` as a target path.
- `docs/examples/email/`, `docs/examples/sms/`, `docs/examples/in-app-notifications/`, and `docs/examples/general-usage/`.
- `docs/developer/DEVELOPMENT-SETUP.md`, `BUILD-AND-TEST.md`, `TESTING-STRATEGY.md`, and `CONTRIBUTION-GUIDE.md`.
- `docs/archive/development-patches/JEXL-001/` through `JEXL-008/` (archive directories are not present in the supplied snapshot).
- `docs/DOCUMENTATION-VERIFICATION-REPORT.md` (final DOC-001.12 deliverable).

Existing documents cover some of these topics, so absence of a target path does not mean absence of source content.

## 8. Consistency and repository observations requiring follow-up

1. **Project version references are inconsistent.** Root `README.md` and `RELEASE-NOTES.md` identify project version `0.8.0`, while `docs/JEXL-007-ARCHITECTURE-TO-IMPLEMENTATION-VERIFICATION-CHECKLIST.md` and the two benchmarking strategy proposal files reference `0.8.19`. The POM must be treated as the version authority during DOC-001.3/001.11; do not silently normalize these values in the inventory stage.
2. **Historical status text may be stale.** Several work-item documents still say source verification or owner-side execution is pending, although later owner evidence and run artifacts exist. Keep those original records unchanged; add status reconciliation only in a clearly identified current summary or release note where supported.
3. **Project version vs dependency baseline must remain distinct.** Documents sometimes label the project version and sometimes the Maven baseline version. The consolidated docs should use explicit labels and derive the project version from `pom.xml`.
4. **Proposal and governing-specification authority needs explicit labels.** The V0.1/V0.2 benchmarking strategy proposals and the integration-load proposal should not be confused with accepted/current specifications.
5. **Root contains JVM crash logs** (`hs_err_pid40580.log`, `hs_err_pid8944.log`). These are diagnostic artifacts, not documentation. Their retention/location is outside DOC-001.1's documentation classification; do not delete them as part of this story.
6. **IDE metadata is present** (`jexl-expression-demo.iml`); it is not documentation.

## 9. Mermaid and link-check observations

- Markdown files: 73.
- Fenced Mermaid blocks: 19.
- Local relative Markdown links detected by a basic scan: 4.
- Missing local link targets detected by that scan: 0.
- Remote URLs, anchor fragments, Mermaid syntax/rendering, shell commands, Maven commands, and examples have not yet been comprehensively validated. Those checks belong to DOC-001.7 and DOC-001.12, with command/example verification also covered by DOC-001.10 and DOC-001.8/001.9.

## 10. Explicit non-actions

- No files were moved, renamed, rewritten, or deleted while preparing this inventory.
- No historical run result was overwritten or removed.
- No production source, POM, or runtime configuration was changed.
- No new architectural decision or implementation behaviour is proposed by this inventory.

## 11. Recommended next step

Review and approve this inventory as the baseline for JEXL-DOC-001.1. After approval, execute JEXL-DOC-001.2 (historical documentation archival) using this classification, preserving originals and validating every archive reference. In parallel, architecture and technical documentation consolidation may begin only after the inventory is accepted.

---

**Owner acceptance:** Pending  
**Inventory prepared from:** `jexl-demo-20261209-1.zip`
