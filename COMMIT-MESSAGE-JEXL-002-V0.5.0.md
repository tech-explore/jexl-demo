release(jexl): close JEXL-002 and publish v0.5.0

- complete JEXL-002 resource-control tasks T01-T08
- add consolidated execution-safety assessment and recovery behaviour flowchart
- document timeout, cancellation, worker-capacity and process-isolation limitations
- consolidate test evidence and owner-confirmed regression status
- advance Maven project version to 0.5.0

Verification: project owner confirmed `mvn clean test` passed against the complete T08 recovery-flowchart archive. ZIP integrity is checked separately.
