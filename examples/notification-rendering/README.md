# Standalone Notification Rendering Examples
This project contains executable examples demonstrating notification content rendering using the JEXL-Demo library.
## Prerequisites
- Java 21
- Apache Maven 3.9+
- JEXL-Demo version `1.0.0` installed in the local Maven repository
## Examples
| Example | Demonstration |
| --- | --- |
| `EmailRenderingExample` | Email subject, plain-text body and HTML body |
| `SmsRenderingExample` | Dynamic SMS message rendering |
| `InAppNotificationRenderingExample` | Notification title, message and conditional details |
## 1. Install the JEXL-Demo library
Run this command from the root of the JEXL-Demo repository:
```javascript
mvn clean install
```
This installs `jexl-expression-demo:1.0.0` into the local Maven repository.
## 2. Run the email example
From the repository root:
```javascript
mvn -f examples/notification-rendering/pom.xml \
  compile exec:java \
  -Dexec.mainClass="org.xplore.bluesky.poc.jexl.examples.EmailRenderingExample"
```
## 3. Run the SMS example
```javascript
mvn -f examples/notification-rendering/pom.xml \
  compile exec:java \
  -Dexec.mainClass="org.xplore.bluesky.poc.jexl.examples.SmsRenderingExample"
```
## 4. Run the in-app notification example
```javascript
mvn -f examples/notification-rendering/pom.xml \
  compile exec:java \
  -Dexec.mainClass="org.xplore.bluesky.poc.jexl.examples.InAppNotificationRenderingExample"
```
## Implementation notes
- Every example has an independent `main()` method.
- Each example creates a `RenderingContext` containing sample data.
- Rendering is performed using `ExpressionTemplateRenderer`.
- The examples use `RestrictedJexlEngine`.
- HTML output uses `renderHtml()` so dynamic values receive context-sensitive HTML encoding.
- Plain-text output uses `renderPlainText()`.
- Renderer resources are closed using try-with-resources.
## Scope
These examples demonstrate content rendering only.
They do not implement:
- Email delivery or SMTP integration.
- SMS delivery or provider integration.
- In-app notification persistence.
- Notification recipient management.
- Delivery status, retry or scheduling logic.
- User notification preferences or consent management.
Those responsibilities belong to the host application or notification delivery infrastructure.
## Dependency
The examples consume the published JEXL-Demo artifact:
`org.xplore.bluesky.poc:jexl-expression-demo:1.0.0`
They do not copy or reimplement the library's rendering functionality.