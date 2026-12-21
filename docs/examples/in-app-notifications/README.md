# In-App Notification Rendering Examples
## Purpose
This example demonstrates how JEXL-Demo can render the content components of an in-app notification.
It covers:
- Notification title.
- Notification message.
- Conditional message content.
- Rendering multiple content fields independently.
**JEXL-Demo renders notification text only. It does not persist, publish, display or deliver in-app notifications.**
## Prerequisites
- Java 21.
- Apache Maven.
- Project dependencies resolved by Maven.
- Familiarity with `RenderingContext` and `ExpressionTemplateRenderer`.
## 1. Prepare the notification context
```javascript
RenderingContext context = new RenderingContext(Map.of(
  "recipientName", "Alex",
  "requestNumber", "REQ-2026-0042",
  "status", "Approved",
  "notificationType", "REQUEST_APPROVED"));
```
The host application is responsible for creating the context from authorized notification data.
## 2. Render a notification title
### Template
```javascript
Request ${status}
```
### Java
```javascript
String title = renderer.renderPlainText(
  titleTemplate,
  context);
```
### Expected output
```javascript
Request Approved
```
## 3. Render a notification message
### Template
```javascript
Hello ${recipientName}, your request ${requestNumber} has been ${status}.
```
### Java
```javascript
String message = renderer.renderPlainText(
  messageTemplate,
  context);
```
### Expected output
```javascript
Hello Alex, your request REQ-2026-0042 has been Approved.
```
The title and message are rendered independently. This allows the host application to store or display them in separate fields.
## 4. Conditional notification content
### Context
```javascript
RenderingContext context = new RenderingContext(Map.of(
  "recipientName", "Alex",
  "requestNumber", "REQ-2026-0042",
  "requiresAction", true));
```
### Template
```javascript
$$if (requiresAction)
Hello ${recipientName}, action is required for request ${requestNumber}.
$$else
Hello ${recipientName}, request ${requestNumber} has no pending action.
$$endif
```
### Java
```javascript
String message = renderer.renderPlainText(
  messageTemplate,
  context);
```
### Expected output
```javascript
Hello Alex, action is required for request REQ-2026-0042.
```
When `requiresAction` is false, the alternative content is rendered.
## 5. Render a notification payload's text fields
A host application may combine independently rendered strings into its own notification model.
```javascript
try (ExpressionTemplateRenderer renderer =
       new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

  String title = renderer.renderPlainText(
    "Request ${status}",
    context);

  String message = renderer.renderPlainText(
    "Hello ${recipientName}, request ${requestNumber} has been ${status}.",
    context);
}
```
The example produces two strings:
| Field | Expected value |
| --- | --- |
| Title | `Request Approved` |
| Message | `Hello Alex, request REQ-2026-0042 has been Approved.` |
The host application decides how these values are mapped into its notification model.
## 6. HTML display considerations
The examples above produce plain-text strings.
If the host application inserts rendered values into an HTML page, it must use an appropriate output-encoding mechanism for the destination context. Alternatively, when rendering an HTML fragment with JEXL-Demo, use `renderHtml(...)` and follow the documented HTML template restrictions.
Do not insert plain-text output into an HTML page as trusted markup.
The renderer does not implement browser-side display, sanitization of arbitrary static HTML, or client-side security controls.
## 7. Host-application responsibilities
The host application remains responsible for:
- Determining the notification recipient.
- Authorizing access to notification data.
- Managing notification types and preferences.
- Persisting notification records.
- Publishing or delivering notifications.
- Displaying the title and message.
- Managing read/unread state.
- Handling acknowledgement and navigation actions.
- Applying retention and audit policies.
## 8. Scope and limitations
| Capability | JEXL-Demo |
| --- | --- |
| Render notification title | Yes |
| Render notification message | Yes |
| Render conditional content | Yes |
| Render HTML fragments with supported encoding | Yes |
| Persist notification records | No |
| Manage notification preferences | No |
| Publish in-app notifications | No |
| Display notifications in a user interface | No |
| Track read/unread status | No |
| Manage notification actions | No |
## Related documentation
- [General Template Rendering](../general-usage/02-template-rendering.md)
- [RenderingContext](../general-usage/03-rendering-context.md)
- [HTML Output Safety](../../architecture/SECURITY-ARCHITECTURE.md)
- [Rendering API Reference](../../user/RENDERING-API-REFERENCE.md)