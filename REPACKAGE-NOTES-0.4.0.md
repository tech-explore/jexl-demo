# Repackaging Notes — JEXL Expression Demo 0.4.0

## Change

The standalone demo has been moved from the former `com.clinical` namespace to the neutral `org.xplore.bluesky` namespace.

- Maven groupId: `org.xplore.bluesky`
- Java base package: `org.xplore.bluesky.poc`
- Demo package: `org.xplore.bluesky.poc.jexl.demo`
- Rendering package: `org.xplore.bluesky.poc.notification.rendering`

All Java package declarations, imports, Maven main-class references, and documentation references have been updated. Java source directories now match the new package hierarchy.

## Compatibility

This is a package and Maven-coordinate change only. JEXL engine configuration, dependencies, expression behavior, security tests, and the v0.4.0 baseline are unchanged.

Consumers referencing the old Java packages or Maven groupId must update their references.

## Verification

Run from the project root:

```bash
mvn clean test
```

The archive has been checked for ZIP integrity. Maven tests have not been executed as part of this repackaging step.
