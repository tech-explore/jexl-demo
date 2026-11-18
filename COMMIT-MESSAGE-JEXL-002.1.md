feat(logging): introduce SLF4J, Log4j2 and Lombok logging foundation

- Add SLF4J 2 API and Log4j2 2 backend as the sole logging provider.
- Add Lombok @Slf4j and Maven annotation processing.
- Configure console logging through log4j2.xml.
- Add safe diagnostics for JEXL rendering, timeout, cancellation and worker-capacity outcomes.
- Avoid logging expression source, context values, rendered output, credentials, secrets and exception messages.
- Add tests for SLF4J provider selection and Log4j2 configuration discovery.
- Document logging levels, permitted diagnostic fields and data-handling restrictions.

Preserve Java 21, Apache Commons JEXL 3.7.1, Maven, and org.xplore.bluesky.poc package namespace.

Release baseline: jexl-expression-demo 0.6.0
