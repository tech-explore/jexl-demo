# JEXL-005-T01 — Supported Content Formats and Output-Safety Policy
**Project:** JEXL Expression Demo
**Story:** JEXL-005 — Validate Output Encoding and Content Safety
**Task:** JEXL-005-T01 — Define Supported Content Formats
**Document Version:** 1.1
**Status:** APPROVED
**Baseline:** JEXL-004 T05 — `0.8.10`
---
## 1. Purpose
Define the content formats supported by the JEXL template-rendering demo and establish the output-safety boundaries for each format.
This document establishes the format policy that subsequent JEXL-005 tasks will implement and validate.
A key architectural distinction is required between:
1. **Output formats** — the representation produced by the rendering engine.
2. **Template authoring formats** — the format in which template authors create and maintain templates.
3. **Content embedded inside another format** — content such as CSS that appears within an HTML document but is not itself a separate output format.
These categories must not be treated as interchangeable. Each has different processing, encoding, validation, and security requirements.
## 2. Content Format Classification
### 2.1 Output formats
Output formats define the representation produced by the renderer and delivered to its consumer.
The MVP supports exactly two primary output formats.
| Format | Identifier | Status | Intended use |
| --- | --- | --- | --- |
| Plain text | `TEXT` | Supported | Text output without HTML interpretation |
| HTML | `HTML` | Supported | HTML documents and fragments, including HTML email bodies |
No additional primary output formats are included in the current scope.
### 2.2 Template authoring formats
Template authoring formats define how template authors create and maintain template content.
| Format | Status | Policy |
| --- | --- | --- |
| Plain text | Supported | Direct authoring of plain-text templates |
| HTML | Supported | Direct authoring of HTML templates |
| Markdown | Deferred | May be introduced as an authoring convenience with controlled conversion to supported output formats |
| XML | Deferred | Not required for the current template-rendering use cases |
| JSON | Deferred | Not required for the current template-rendering use cases |
Markdown, XML, and JSON must not be treated as supported output formats merely because they may be useful for authoring or structured data.
If Markdown authoring is introduced later, the conversion process must produce a supported output format, such as HTML or plain text. The resulting HTML must follow the HTML output-safety policy.
Raw HTML passthrough from Markdown must not be enabled by default.
### 2.3 Content embedded inside another format
Some content formats may be embedded within a supported output format.
Their presence does not make them independent output formats.
| Embedded content | Parent format | Status | Policy |
| --- | --- | --- | --- |
| CSS | HTML | Restricted | Static, trusted styling may be included in authorized HTML templates |
| JavaScript | HTML | Unsupported | No script interpolation or executable script content |
| SVG | HTML | Unsupported | No arbitrary or executable SVG content |
| Raw HTML supplied as a dynamic value | HTML | Unsupported | Dynamic values are data, not markup |
CSS is therefore not a primary output format or an independently supported template authoring format in this MVP.
It is a restricted embedded content type within trusted HTML templates.
## 3. Format Selection
The output format must be selected through trusted template or rendering configuration metadata.
Requirements:
1. The output format must not be inferred from a dynamic variable.
2. Untrusted context values must not be able to change the output format.
3. The renderer must reject unsupported or unknown format identifiers.
4. The selected output format must determine the rendering and encoding policy.
5. The renderer must not silently fall back to another output format.
6. Template authoring format and output format must remain conceptually separate, even when they are the same format.
If a future authoring format requires conversion, that conversion must be an explicit and controlled rendering step.
## 4. Plain-Text Output Policy
`TEXT` represents output intended to be consumed as plain text.
Requirements:
- Preserve intended characters and text content.
- Preserve defined newline behavior.
- Do not interpret dynamic values as HTML markup.
- Do not HTML-escape all plain-text output as a substitute for correct content handling.
- If plain-text output is subsequently embedded inside an HTML document, the receiving HTML context must apply the appropriate HTML encoding.
The plain-text renderer is responsible for producing text. The receiving application is responsible for declaring and handling it as plain text.
## 5. HTML Output Policy
`HTML` represents output intended to be interpreted as HTML.
Dynamic values must be encoded according to their destination context.
| Destination context | Required handling |
| --- | --- |
| HTML text node | HTML text-context encoding |
| Quoted HTML attribute | HTML attribute-context encoding |
| URL attribute | URL validation and scheme policy, followed by HTML attribute encoding |
| URL component | URL-component encoding during URL construction |
| JavaScript context | Not supported |
| CSS context | Dynamic interpolation not supported |
| Raw HTML interpolation | Not supported |
A generic HTML encoder must not be treated as a universal solution for all HTML contexts.
### 5.1 URL handling
URL handling requires separate validation and encoding.
The renderer or an explicitly defined URL-handling component must:
1. Apply an allowed-scheme policy.
2. Reject disallowed or dangerous schemes.
3. Construct URLs using correctly encoded dynamic components.
4. Encode the final URL for its HTML attribute context.
HTML attribute encoding alone does not establish that a URL is safe.
### 5.2 Static template markup
Static HTML authored directly in a template is treated as template content, not as an untrusted dynamic value.
This does not mean arbitrary template markup is inherently safe.
Template creation, review, publication, and modification must remain controlled by the application.
Dynamic values must not be allowed to introduce executable markup through interpolation.
## 6. Email Template Support
Email templates are an important use case for the supported output formats.
The MVP should support an email message containing two representations of the same logical content:
1. HTML representation.
2. Plain-text representation.
These are two output representations of one email message, not two unrelated template formats.
### 6.1 Multipart email representation
Where supported by the email delivery adapter, the message should be delivered using a `multipart/alternative` representation.
| Part | Content type | Purpose |
| --- | --- | --- |
| HTML alternative | `text/html` | Rich HTML email presentation |
| Plain-text alternative | `text/plain` | Readable fallback for text-only clients and accessibility needs |
Each representation must be rendered and validated according to its own output-safety policy.
The HTML alternative must use context-sensitive HTML encoding.
The plain-text alternative must preserve intended text and newline behavior without HTML interpretation.
The two alternatives must represent the same logical message.
### 6.2 Email CSS policy
Email HTML may require CSS styling.
The MVP policy is:
- Static CSS authored by an authorized template author may be included in trusted HTML templates.
- CSS is treated as embedded content within HTML.
- CSS is not a separate JEXL output format.
- Untrusted dynamic values must not be interpolated into CSS.
- Dynamic CSS expressions and arbitrary style injection are unsupported.
- CSS must not be treated as a JavaScript-like execution context.
- Email-specific CSS inlining may be considered as a separate future rendering capability.
The inclusion of CSS in a trusted template does not remove the need for template review and publication controls.
## 7. Markdown, XML, and JSON Policy
### 7.1 Markdown
Markdown is deferred as a template authoring capability.
If introduced in a future story:
- Markdown must be converted through an explicitly selected and controlled renderer.
- The generated HTML must follow the HTML output-safety policy.
- The generated plain-text alternative must follow the plain-text output policy.
- Raw HTML passthrough must remain disabled unless separately reviewed and approved.
- Conversion and sanitization behavior must be tested independently.
Markdown must not be introduced as a new output format without a separate architecture decision.
### 7.2 XML
XML is deferred.
If a future requirement introduces XML output, it will require a dedicated XML serialization and escaping policy, including correct handling of XML text, attributes, namespaces, and parser-sensitive constructs.
HTML encoding must not be reused as an XML encoding strategy.
### 7.3 JSON
JSON is deferred.
If a future requirement introduces JSON output, it will require a dedicated serialization policy and validation of JSON strings, values, and structural boundaries.
HTML encoding must not be reused as a JSON serialization strategy.
## 8. Encoding Versus Sanitization
Encoding and sanitization are separate operations.
**Encoding** represents data safely in a particular output context.
**Sanitization** examines markup or other content and removes or transforms content that is not permitted by a defined policy.
The MVP policy is:
- Dynamic values are data, not markup.
- Dynamic values are encoded for their output context.
- Raw HTML supplied through dynamic variables is not supported.
- Limited or user-supplied HTML is not supported.
- No generic sanitizer is introduced as a substitute for context-sensitive encoding.
- CSS embedded in trusted templates remains subject to template governance and review.
Any future limited-HTML feature requires a separately approved allowlist policy and a vetted sanitization implementation.
## 9. Unsupported Contexts
The following interpolation contexts are explicitly outside the supported contract:
- JavaScript source and event-handler attributes.
- CSS source and dynamic style expressions.
- Raw HTML insertion.
- Executable SVG content.
- Dynamic script construction.
- Unrestricted embedded markup.
Templates requiring these contexts must be rejected or redesigned to use supported output contexts.
## 10. Failure Handling
Output-safety failures must fail closed.
Requirements:
- Unsupported output formats must be rejected.
- Unsupported authoring formats must not be silently interpreted as another format.
- Invalid or unsafe URL values must not be emitted as accepted links.
- Encoding failures must not trigger raw-value fallback.
- Partially rendered output must not be presented as successful output.
- Error responses and operational diagnostics must not expose expression source, sensitive context values, or rendered content.
Failure handling and its tests will be implemented and verified in subsequent JEXL-005 tasks.
## 11. Responsibilities
| Component | Responsibility |
| --- | --- |
| Template configuration | Declare trusted authoring and output formats |
| Template renderer | Apply the selected rendering and encoding policy |
| Authoring conversion component | Convert an explicitly supported authoring format into a supported output representation |
| Context boundary | Enforce existing context restrictions |
| HTML output handling | Encode dynamic values for their destination contexts |
| URL handling | Validate URLs and encode URL components and attributes appropriately |
| Email delivery adapter | Deliver HTML and plain-text alternatives where supported |
| Template governance | Control creation, review, publication, and modification of trusted template content |
| Application consumer | Handle plain-text and HTML output according to the declared format |
## 12. Acceptance Criteria Mapping
| Acceptance criterion | T01 outcome |
| --- | --- |
| Context-sensitive output encoding | Policy defined |
| HTML and plain-text behavior | Formats and boundaries defined |
| Untrusted values cannot inject executable markup | Supported and unsupported contexts defined |
| Rendering failures are handled safely | Fail-closed policy defined |
Implementation and test evidence remain outstanding.
## 13. Decisions for Subsequent Tasks
| Task | Responsibility |
| --- | --- |
| JEXL-005-T02 | Implement HTML output encoding and test text, attribute, and URL contexts |
| JEXL-005-T03 | Implement and verify plain-text output handling |
| JEXL-005-T04 | Validate untrusted values across supported template contexts |
| JEXL-005-T05 | Validate encoding/sanitization boundaries and unsupported markup |
Email multipart delivery and any future Markdown conversion implementation must not be assumed to be completed by T01. They require implementation scope and validation when introduced.
## 14. T01 Completion Status
**Proposed output formats:** `TEXT`, `HTML`.
**Proposed template authoring formats:** Plain text and HTML.
**Markdown authoring:** Deferred.
**XML and JSON output:** Deferred.
**Email representation:** HTML and plain-text alternatives.
**CSS:** Restricted static styling within trusted HTML templates; no dynamic CSS interpolation.
**JavaScript:** Unsupported.
**Raw dynamic HTML:** Unsupported.
**Limited HTML sanitization:** Not included in the MVP.
**Implementation:** Deferred to T02–T05 and any separately approved future work.
**Status:** APPROVED
---
**End of JEXL-005-T01 — Supported Content Formats and Output-Safety Policy v1.1**