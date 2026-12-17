# Example 02 — Template Rendering
## Purpose
This example demonstrates template composition with the JEXL-Demo `ExpressionTemplateRenderer`.
It covers:
- Static text and dynamic interpolation.
- Conditional sections.
- Alternative conditional branches.
- List iteration.
- Nested conditions and iteration.
- Plain-text output.
- HTML output and dynamic-value encoding.
- Empty and missing collection behavior.
The renderer parses the supported template syntax into a controlled internal template tree and evaluates expressions through the restricted JEXL engine.
It does not expose the complete Apache Commons JEXL Template Language (JXLT) directive set.
## Prerequisites
- Java 21.
- Apache Maven 3.9 or later.
- Project dependencies resolved by Maven.
- Familiarity with `RenderingContext` and `ExpressionTemplateRenderer`.
Run project commands from the repository root.
## 1. Template syntax overview
The renderer supports the following constructs:
| Construct | Syntax | Purpose |
| --- | --- | --- |
| Static text | Ordinary text | Preserved in the rendered output |
| Expression interpolation | `${expression}` | Evaluates and inserts a dynamic value |
| Alternative interpolation | `#{expression}` | Supported interpolation form |
| Conditional start | `$$if (condition)` | Starts a conditional section |
| Alternative branch | `$$else` | Starts the alternative branch |
| Conditional end | `$$endif` | Ends the conditional section |
| Iteration start | `$$for (var item : collection)` | Iterates over a supported collection |
| Iteration end | `$$endfor` | Ends the iteration section |
Nested conditional sections and nested list iteration are supported.
Other script directives and external template includes are not supported.
## 2. Static text and interpolation
### Purpose
Insert dynamic values into a static template.
### Context
| Variable | Value |
| --- | --- |
| `recipientName` | `Alex` |
| `requestNumber` | `REQ-2026-0042` |
### Template
```javascript
Hello ${recipientName},

Your request ${requestNumber} has been received.

Thank you.
```
### Expected output
```javascript
Hello Alex,

Your request REQ-2026-0042 has been received.

Thank you.
```
### Explanation
- Static text is retained.
- `${recipientName}` is evaluated against the supplied rendering context.
- `${requestNumber}` is evaluated independently.
- The renderer returns the composed result as a `String`.
## 3. Conditional rendering
### Purpose
Render different content depending on a Boolean expression.
### Context
| Variable | Value |
| --- | --- |
| `enabled` | `true` |
| `recipientName` | `Alex` |
### Template
```javascript
$$if (enabled)
Hello ${recipientName}, your request is ready.
$$else
Your request is not currently enabled.
$$endif
```
### Expected output
```javascript
Hello Alex, your request is ready.
```
### Alternative input
Set `enabled` to `false`.
Expected output:
```javascript
Your request is not currently enabled.
```
### Explanation
The renderer evaluates the condition and renders only the selected branch. Dynamic interpolation within the selected branch is evaluated using the same rendering context.
## 4. Conditional business rule
### Purpose
Combine multiple conditions to select a template section.
### Context
| Variable | Value |
| --- | --- |
| `accountActive` | `true` |
| `paymentApproved` | `true` |
| `accountReference` | `ACC-1042` |
### Template
```javascript
$$if (accountActive && paymentApproved)
Account ${accountReference} is eligible for processing.
$$else
Account ${accountReference} requires manual review.
$$endif
```
### Expected output
```javascript
Account ACC-1042 is eligible for processing.
```
### Alternative input
Set `paymentApproved` to `false`.
Expected output:
```javascript
Account ACC-1042 requires manual review.
```
### Explanation
Both conditions must evaluate to true for the first branch to be selected.
## 5. List iteration
### Purpose
Render a repeated section for each item in a collection.
### Context
| Variable | Value |
| --- | --- |
| `items` | `["Clinical", "Security", "Notification"]` |
### Template
```javascript
Enabled modules:
$$for (var item : items)
- ${item}
$$endfor
```
### Expected output
```javascript
Enabled modules:
- Clinical
- Security
- Notification
```
### Explanation
- The loop variable `item` is available within the iteration body.
- Each scalar collection entry is rendered in turn.
- The renderer applies the configured iteration and collection-entry limits.
This example intentionally uses scalar collection entries. Supplying nested maps or lists does not imply that arbitrary member access is permitted by the restricted expression profile.
## 6. Nested conditional sections
### Purpose
Demonstrate conditional sections within another conditional section.
### Context
| Variable | Value |
| --- | --- |
| `accountActive` | `true` |
| `subscriptionActive` | `true` |
| `trialAccount` | `false` |
| `accountReference` | `ACC-1042` |
### Template
```javascript
$$if (accountActive)
Account ${accountReference} is active.

$$if (subscriptionActive)
Subscription is active.
$$else
Subscription is inactive.
$$endif

$$if (trialAccount)
Trial account.
$$else
Standard account.
$$endif

$$else
Account is inactive.
$$endif
```
### Expected output
```javascript
Account ACC-1042 is active.

Subscription is active.

Standard account.
```
### Explanation
The renderer supports nested conditional sections. Each condition is evaluated within the current rendering scope.
## 7. Nested list iteration
### Purpose
Demonstrate nested iteration using collections of scalar values.
### Context
| Variable | Value |
| --- | --- |
| `departments` | `["Clinical", "Operations"]` |
| `roles` | `["Reader", "Administrator"]` |
### Template
```javascript
Department and available roles:

$$for (var department : departments)
Department: ${department}
$$for (var role : roles)
  - ${role}
$$endfor

$$endfor
```
### Expected output
```javascript
Department and available roles:

Department: Clinical
  - Reader
  - Administrator

Department: Operations
  - Reader
  - Administrator
```
### Explanation
Nested iteration is supported. The example uses two independent scalar collections rather than iterating through object properties.
The aggregate template-iteration budget applies across the rendering operation, including nested loops.
## 8. Empty collection behavior
### Purpose
Demonstrate rendering when a collection contains no entries.
### Context
| Variable | Value |
| --- | --- |
| `items` | `[]` |
### Template
```javascript
Items:
$$for (var item : items)
- ${item}
$$endfor
End of list.
```
### Expected output
```javascript
Items:
End of list.
```
### Explanation
An empty collection renders no loop body. Static text before and after the loop remains in the output.
A missing collection is different from an empty collection. Under strict JEXL behavior, a missing collection fails rather than silently behaving as an empty collection.
## 9. Plain-text rendering
### Purpose
Render output intended to be delivered or displayed as plain text.
Use:
```javascript
renderer.renderPlainText(template, context);
```
### Template
```javascript
Hello ${recipientName},

Your request ${requestNumber} has been approved.
```
### Context
| Variable | Value |
| --- | --- |
| `recipientName` | `Alex` |
| `requestNumber` | `REQ-2026-0042` |
### Expected output
```javascript
Hello Alex,

Your request REQ-2026-0042 has been approved.
```
### Output handling
Plain-text rendering preserves special characters and markup-looking values. It does not HTML-escape dynamic content.
The integrating application must deliver the result as plain text, for example:
```javascript
Content-Type: text/plain; charset=UTF-8
```
Do not insert plain-text output into an HTML document as though it were safe HTML.
## 10. HTML rendering and dynamic-value encoding
### Purpose
Demonstrate the constrained HTML rendering path.
Use:
```javascript
renderer.renderHtml(template, context);
```
### Context
| Variable | Value |
| --- | --- |
| `recipientName` | `<Alex & Jordan>` |
| `requestReference` | `REQ-2026-0042` |
### Template
```javascript
<p>Hello ${recipientName},</p>
<p>Your request ${requestReference} is ready.</p>
```
### Expected output
```javascript
<p>Hello &lt;Alex &amp; Jordan&gt;,</p>
<p>Your request REQ-2026-0042 is ready.</p>
```
### Explanation
The HTML rendering path encodes dynamic values in supported HTML text and quoted-attribute contexts.
URL attribute values are validated before attribute encoding.
Dynamic interpolation in unsupported positions is rejected, including:
- Unquoted attributes.
- Script content.
- Style content.
- HTML comments.
- Other unsupported markup positions.
Static template markup is preserved. It must therefore come from a trusted and reviewed template source.
**Important:** HTML output encoding is not HTML sanitization. The renderer is not a general-purpose HTML5 parser or sanitizer.
## 11. Deterministic rendering and output snapshots
### Purpose
Demonstrate the expected behavior when the same template is rendered repeatedly with identical input.
Given an unchanged template and identical rendering context:
- The renderer produces deterministic output.
- The result is returned as an immutable `String`.
- The integrating application can persist the rendered result as a content snapshot.
A persisted rendered result can be retained as the accepted content for a later delivery operation. Subsequent template changes do not alter that already-rendered string.
JEXL-Demo itself does not provide persistent storage or notification delivery.
## 12. Resource controls
Template rendering is bounded by the configured resource-control settings.
Relevant controls include:
| Control | Purpose |
| --- | --- |
| `maxTemplateIterations` | Limits aggregate template-loop iterations |
| `maxCollectionEntries` | Limits entries in an individual collection |
| Execution deadline | Bounds the time allowed for evaluation |
| Rendered-output limit | Bounds the size of generated output |
The documented default for `maxTemplateIterations` is 1,000. Other limits should be read from the active `ResourceControlConfig` rather than assumed from this example.
These are in-process resource controls. A caller timeout or cancellation request is not proof that a non-cooperative computation has been forcibly terminated or that its resources have already been reclaimed.
## 13. Unsupported template constructs
The supported directive subset is deliberately limited to:
```javascript
$$if (condition)
$$else
$$endif
$$for (var item : collection)
$$endfor
```
The following capabilities must not be assumed:
- Arbitrary JXLT script directives.
- External template includes.
- General-purpose template inheritance.
- Arbitrary Java object access.
- Unrestricted nested map or collection member access.
Unsupported directives and external includes are rejected.
## 14. Execution and verification
The template examples in this document are template inputs and expected results. They are intended to be executed through the project's `ExpressionTemplateRenderer` API with a validated `RenderingContext`.
The project does not provide a standalone template-rendering command equivalent to the expression console demo.
For implementation-level verification, run the automated test suite from the repository root:
```javascript
mvn clean test
```
The renderer and its tests are the authoritative source for supported syntax, evaluation behavior, output handling, and resource limits.
When integrating these examples into another Java application:
1. Configure the restricted JEXL engine and renderer using the project's supported configuration.
2. Construct a `RenderingContext` containing supported input values.
3. Select `renderPlainText(...)` for plain-text output or `renderHtml(...)` for supported HTML output.
4. Supply the template and context to the renderer.
5. Handle validation, rendering, and resource-control failures according to the host application's error-handling policy.
Refer to the Rendering API Reference and Configuration Guide for the detailed API and configuration contracts.
## 15. Related documentation
- `docs/user/RENDERING-API-REFERENCE.md`
- `docs/user/CONFIGURATION-GUIDE.md`
- `docs/technical/OUTPUT-SAFETY.md`
- `docs/technical/RESOURCE-CONTROLS.md`
- `docs/technical/TENANT-ISOLATION.md`
## Limitations
This example demonstrates template composition and rendering. It does not implement:
- Email, SMS, or in-app notification delivery.
- Template persistence or version management.
- External template loading or inclusion.
- Authentication or authorization.
- Tenant resolution.
- Arbitrary Java object access.
- General-purpose HTML sanitization.
- Hard process-level CPU or memory isolation.