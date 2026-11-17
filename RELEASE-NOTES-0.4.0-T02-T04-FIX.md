# Release notes — JEXL 0.4.0 T02–T04 test correction

- Corrected T03 denial assertions to include expression compilation inside the denial boundary. JEXL can reject `new(...)` during parsing when construction is disabled.
- Corrected T04 static probes to use JEXL static-reference syntax (`@fully.qualified.Class@member`).
- T04 assertions now accept explicit JEXL parse-time or evaluation-time rejection, while failing if any restricted static operation returns a value.
- No production engine configuration, dependencies, or Maven build configuration changed.
- Maven tests were not run in the packaging environment; run `mvn clean test` locally.
