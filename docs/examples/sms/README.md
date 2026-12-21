# SMS Notification Rendering Examples
## Purpose
This example demonstrates how JEXL-Demo can render the text content of an SMS notification.
It covers:
- Dynamic recipient-specific values.
- Conditional message content.
- Plain-text rendering.
- Message-length considerations.
**JEXL-Demo renders SMS text only. It does not connect to an SMS gateway or send messages.**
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
  "status", "approved"));
```
The host application is responsible for retrieving and authorizing these values.
## 2. Render a basic SMS message
### Template
```javascript
Hello ${recipientName}, your request ${requestNumber} has been ${status}.
```
### Java
```javascript
String smsMessage = renderer.renderPlainText(
  smsTemplate,
  context);
```
### Expected output
```javascript
Hello Alex, your request REQ-2026-0042 has been approved.
```
The output is a Java `String` containing the rendered SMS text.
## 3. Render conditional message content
A template can select content based on a Boolean value.
### Context
```javascript
RenderingContext context = new RenderingContext(Map.of(
  "recipientName", "Alex",
  "requestNumber", "REQ-2026-0042",
  "approved", true));
```
### Template
```javascript
$$if (approved)
Hello ${recipientName}, request ${requestNumber} is approved.
$$else
Hello ${recipientName}, request ${requestNumber} requires review.
$$endif
```
### Java
```javascript
String smsMessage = renderer.renderPlainText(
  smsTemplate,
  context);
```
### Expected output
```javascript
Hello Alex, request REQ-2026-0042 is approved.
```
When `approved` is false, the alternative message is rendered.
## 4. Render a concise notification
SMS messages often have a limited content budget. Keep templates concise and avoid unnecessary content.
### Template
```javascript
Request ${requestNumber}: ${status}. Review: ${shortUrl}
```
### Context
```javascript
RenderingContext context = new RenderingContext(Map.of(
  "requestNumber", "REQ-2026-0042",
  "status", "Approved",
  "shortUrl", "https://example.com/r/42"));
```
### Expected output
```javascript
Request REQ-2026-0042: Approved. Review: https://example.com/r/42
```
The example uses a short URL supplied by the host application. JEXL-Demo does not create or shorten URLs.
## 5. Message-length considerations
The renderer enforces its configured maximum rendered-output length. This is a general output limit, not an SMS segmentation or gateway limit.
Actual SMS length and segmentation depend on factors such as:
- Character encoding.
- GSM-7 versus Unicode encoding.
- Gateway behavior.
- Provider-specific limits.
- Message concatenation and segmentation rules.
The host application must calculate or validate the final message length according to the selected SMS provider and encoding rules.
Do not assume that a message fitting a particular Java character count will fit into one SMS segment.
## 6. Run rendering
```javascript
try (ExpressionTemplateRenderer renderer =
       new ExpressionTemplateRenderer(RestrictedJexlEngine.create())) {

  String smsMessage = renderer.renderPlainText(
    smsTemplate,
    context);
}
```
The result can be passed to an SMS integration owned by the host application.
## 7. Host-application responsibilities
The host application remains responsible for:
- Validating and normalizing the destination phone number.
- Authorizing the notification content.
- Applying consent and opt-out rules.
- Applying provider-specific message-length and encoding rules.
- Selecting an SMS gateway.
- Sending the SMS.
- Handling retries, failures and delivery receipts.
- Applying rate limits and provider quotas.
## 8. Scope and limitations
| Capability | JEXL-Demo |
| --- | --- |
| Render SMS text | Yes |
| Render conditional content | Yes |
| Enforce configured output-length limit | Yes |
| Calculate SMS segment count | No |
| Normalize phone numbers | No |
| Manage consent or opt-outs | No |
| Connect to an SMS gateway | No |
| Send SMS | No |
| Track delivery status | No |
## Related documentation
- [General Template Rendering](../general-usage/02-template-rendering.md)
- [RenderingContext](../general-usage/03-rendering-context.md)
- [Rendering API Reference](../../user/RENDERING-API-REFERENCE.md)