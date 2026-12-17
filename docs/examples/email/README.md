# Email Notification Rendering Examples
## Purpose
This example demonstrates how JEXL-Demo can render the individual content components of an email notification:
- Subject.
- Plain-text body.
- HTML body.
The examples use `ExpressionTemplateRenderer` and `RenderingContext`.
**JEXL-Demo renders content only. It does not create MIME messages, send emails, manage recipients, or provide an email-delivery service.**
## Prerequisites
- Java 21.
- Apache Maven.
- Project dependencies resolved by Maven.
- Familiarity with `RenderingContext` and `ExpressionTemplateRenderer`.
## 1. Prepare the notification context
The host application prepares the values that are authorized for the notification.
```javascript
RenderingContext context = new RenderingContext(Map.of(
  "recipientName", "Alex",
  "requestNumber", "REQ-2026-0042",
  "status", "Approved",
  "actionUrl", "https://example.com/requests/REQ-2026-0042"));
```
The values are illustrative. In a real application, they should be obtained and authorized by the host application.
## 2. Render the email subject
### Template
```javascript
Request ${requestNumber} — ${status}
```
### Java
```javascript
String subject = renderer.renderPlainText(
  "Request ${requestNumber} — ${status}",
  context);
```
### Expected output
```javascript
Request REQ-2026-0042 — Approved
```
The subject is rendered as plain text.
**Host-application responsibility:** Before using the rendered value as an email header, validate its length and reject carriage-return and line-feed characters. The renderer does not implement email-header validation.
## 3. Render the plain-text body
### Template
```javascript
Hello ${recipientName},

Your request ${requestNumber} has been ${status}.

You can review the request using the link below:

${actionUrl}

Thank you.
```
### Java
```javascript
String plainTextBody = renderer.renderPlainText(
  plainTextTemplate,
  context);
```
### Expected output
```javascript
Hello Alex,

Your request REQ-2026-0042 has been Approved.

You can review the request using the link below:

https://example.com/requests/REQ-2026-0042

Thank you.
```
Plain-text rendering does not apply HTML escaping. The host application should transport this output as plain text with an explicit character encoding.
## 4. Render the HTML body
For HTML output, use `renderHtml(...)`.
### Template
```javascript
<!DOCTYPE html>
<html>
  <body>
    <p>Hello ${recipientName},</p>

    <p>
      Your request <strong>${requestNumber}</strong>
      has been ${status}.
    </p>

    <p>
      <a href="${actionUrl}">Review your request</a>
    </p>
  </body>
</html>
```
### Java
```javascript
String htmlBody = renderer.renderHtml(
  htmlTemplate,
  context);
```
### Expected output
```javascript
<!DOCTYPE html>
<html>
  <body>
    <p>Hello Alex,</p>

    <p>
      Your request <strong>REQ-2026-0042</strong>
      has been Approved.
    </p>

    <p>
      <a href="https://example.com/requests/REQ-2026-0042">Review your request</a>
    </p>
  </body>
</html>
```
The renderer encodes dynamic interpolations according to the detected HTML context:
- HTML text nodes receive text-context encoding.
- Quoted attribute values receive attribute-context encoding.
- URL attributes such as `href` receive URL validation and attribute encoding.
The URL attribute validator permits `http`, `https` and `mailto` schemes when a scheme is supplied. Relative URLs are also supported. Protocol-relative URLs are rejected.
Dynamic expressions are not supported inside script content, style content, HTML comments, event-handler attributes or style attributes.
## 5. Handling untrusted values
Consider a recipient name containing HTML markup:
```javascript
Alex <script>alert('test')</script>
```
When rendered into an HTML text node using `renderHtml(...)`, the dynamic value is encoded so it is displayed as text rather than interpreted as markup.
Do not concatenate untrusted values into HTML templates before rendering. Keep the template structure separate from the dynamic context values.
The HTML encoder is not a general-purpose HTML sanitizer. It does not validate the safety of arbitrary static template markup. Templates themselves must be controlled and reviewed.
## 6. Render all email components
A host application can render the subject and body independently:
```javascript
try (ExpressionTemplateRenderer renderer =
       new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

  String subject = renderer.renderPlainText(
    "Request ${requestNumber} — ${status}",
    context);

  String plainTextBody = renderer.renderPlainText(
    plainTextTemplate,
    context);

  String htmlBody = renderer.renderHtml(
    htmlTemplate,
    context);
}
```
The returned strings can then be passed to an email composition component owned by the host application.
This example deliberately does not implement that composition or delivery step.
## 7. Host-application responsibilities
The host application remains responsible for:
- Validating the recipient address.
- Authorizing access to notification data.
- Validating the rendered subject for email-header safety.
- Selecting the appropriate MIME structure and character encoding.
- Setting the sender, recipient and reply-to headers.
- Handling attachments, if required.
- Applying email-specific policies.
- Sending the message through an email provider.
- Handling retries, delivery failures and delivery status.
## 8. Scope and limitations
| Capability | JEXL-Demo |
| --- | --- |
| Render email subject text | Yes |
| Render plain-text email body | Yes |
| Render HTML email body | Yes |
| Encode dynamic HTML interpolations | Yes |
| Validate supported dynamic URL attributes | Yes |
| Validate email addresses | No |
| Validate email headers | No |
| Create MIME messages | No |
| Send email | No |
| Track delivery or bounces | No |
## Related documentation
- [General Template Rendering](../general-usage/02-template-rendering.md)
- [RenderingContext](../general-usage/03-rendering-context.md)
- [HTML Output Safety](../../architecture/SECURITY-ARCHITECTURE.md)
- [Rendering API Reference](../../user/RENDERING-API-REFERENCE.md)