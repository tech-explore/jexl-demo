 docs(jexl): consolidate JEXL-002 execution-safety evidence

- add consolidated execution-safety report and acceptance assessment
- record resource-control defaults and enforcement semantics
- document timeout, cancellation and process-isolation limitations
- consolidate JEXL-002 test evidence and verification status
- record safe operational logging recommendations

JEXL-002 T01-T07 were confirmed passed by the project owner.
Final regression execution for the T08 archive remains pending.

- Documented recovery behaviour flowchart and the distinction between caller timeout, worker termination, capacity recovery, and external process recovery.
