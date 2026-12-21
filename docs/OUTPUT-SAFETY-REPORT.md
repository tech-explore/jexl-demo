# JEXL-005 Output-Safety Report

**Project version:** `0.8.0`  
**Current task:** JEXL-005-T04 — Validate Untrusted Variable Content  
**Status:** T01–T03 accepted by project owner; T04 implementation delivered for project-owner Maven verification

## 1. Scope

This increment adds an explicit HTML rendering entry point while preserving the existing `render(...)` behavior for backward compatibility. It addresses HTML text nodes, quoted attributes, and URL attributes. It does not add Markdown, XML, JSON, CSS, JavaScript, or raw-HTML dynamic interpolation support.

## 2. API behavior

- `render(template, context)` retains the pre-existing plain-text/raw interpolation contract. It is not an HTML-safe API.
- `renderHtml(template, context)` encodes dynamic values for the detected HTML destination context.
- Static template markup is retained as authored. Template authorship and publication therefore remain trusted operations and require application governance.

## 3. Encoding rules

| Context | Behavior |
|---|---|
| HTML text node | Encode `&`, `<`, and `>` |
| Quoted HTML attribute | Encode `&`, `<`, `>`, double quote, apostrophe, and backtick |
| URL attribute | Validate URI syntax and allowed scheme, then apply quoted-attribute encoding |
| Unquoted attribute | Reject dynamic interpolation |
| Script/style content | Reject dynamic interpolation |
| HTML comment / unsupported tag position | Reject dynamic interpolation |

URL schemes explicitly allowed by this increment are `http`, `https`, and `mailto`; relative references are accepted. Protocol-relative URLs and values containing whitespace/control characters are rejected. This is a deliberately narrow PoC policy, not a complete destination allowlist or SSRF defense. Applications may need stricter host/destination policy.

## 4. Security boundaries and limitations

- Encoding is not sanitization.
- Dynamic values are treated as data, never trusted markup.
- Static template HTML is not sanitized by this renderer; template source must be trusted and reviewed.
- CSS is not a supported dynamic interpolation context.
- JavaScript, event-handler attributes, CSS/style attributes, SVG, raw HTML, and unquoted attribute interpolation are unsupported.
- Context detection is a deliberately limited lexical recognizer for ordinary HTML text and quoted attributes, not a complete HTML5 parser. Complex/malformed markup must not be used as a template input; a production-grade implementation should use a vetted context-aware templating/encoding library or HTML parser.
- URL scheme validation does not establish that a destination is trustworthy. Host allowlists, redirect policy, and application-specific destination rules remain separate controls.
- The legacy `render(...)` method is not safe for producing HTML. Callers must explicitly use `renderHtml(...)` for HTML output.

## 5. Test coverage added

`HtmlOutputEncodingTest` covers:

1. HTML text special characters while preserving static template markup.
2. User-supplied markup and script-like values rendered as text.
3. Quoted attribute injection attempts.
4. Rejection of unquoted attributes and script contexts.
5. Allowed HTTPS URL encoding and rejection of `javascript:` and `data:` schemes.
6. Backward compatibility of the original `render(...)` method.

## 6. Verification status

The source and test additions are included in the delivery. Maven is not available in the package-preparation environment, so `mvn clean test` has not been executed here. The project owner must run the full suite and report results. ZIP integrity verification is separate from Maven test verification.

## 7. Deferred validation

- Plain-text output contract: JEXL-005-T03.
- Untrusted values in conditional sections and broader context coverage: JEXL-005-T04.
- Sanitization boundaries and policy validation: JEXL-005-T05.
- Consider replacing the lexical HTML context recognizer with a vetted parser/encoder before any production use.


## JEXL-005-T03 — Plain-text output handling

An explicit `renderPlainText(template, context)` API now names the plain-text output contract. The legacy `render(...)` method remains unchanged and equivalent. Plain-text rendering preserves dynamic values as-is, including HTML-looking markup, special characters, LF/CRLF sequences and trailing newlines. It intentionally does not HTML-escape content because doing so would alter plain text.

The renderer cannot dictate how a downstream browser or client interprets the returned string. Callers must use an appropriate plain-text media type (for example, `text/plain; charset=UTF-8`) and must not embed this output as trusted HTML. Use `renderHtml(...)` when HTML output is intended.

Automated coverage added in `PlainTextOutputHandlingTest`: literal special characters/markup, static newline preservation, dynamic newline preservation, and compatibility with the legacy `render(...)` method. Maven verification is pending project-owner execution.

## JEXL-005-T04 — Untrusted variable context coverage

Added regression coverage for untrusted values in HTML text nodes, quoted attributes, URL attributes, and conditional sections. The tests verify that markup/script-like values remain encoded as data, attribute delimiters are encoded, URL scheme validation remains active, and selecting a conditional branch does not bypass the normal context-specific encoding rules.

No production renderer behavior or supported output context was expanded in this increment. The constrained lexical HTML context recognizer remains a documented limitation; static template HTML remains trusted input and is not sanitized.

**Verification:** T04 passed based on project-owner confirmation of `mvn clean test`. T05 is delivered for project-owner verification; Maven is unavailable in the package-preparation environment.


## 8. JEXL-005-T05 — Sanitization boundaries

The PoC deliberately does **not** implement an HTML sanitizer or a limited-HTML allowlist. Encoding and sanitization are separate controls with different purposes:

- **Output encoding** treats a dynamic value as data and encodes it for a supported destination context. This is implemented for HTML text nodes and supported quoted attributes.
- **Sanitization** parses and applies a policy to markup, deciding which elements, attributes, and URL destinations may remain. This is not implemented.

Dynamic values are encoded or rejected according to the existing context rules; the renderer does not attempt to repair or sanitize dangerous markup. Static HTML in a template is preserved as authored and is therefore trusted input. A template containing a static script element or event-handler attribute is not made safe by `renderHtml(...)`. Template source must be controlled, reviewed, and protected from untrusted authors.

No limited HTML support is claimed. JavaScript, CSS interpolation, event-handler attributes, raw dynamic HTML, unsupported attribute positions, and unsupported URL schemes remain unsupported or rejected. URL scheme validation is not a host allowlist, redirect policy, or destination-trust guarantee.

The new `OutputSanitizationBoundaryTest` verifies that dynamic markup is encoded, trusted static markup is preserved (demonstrating the boundary rather than endorsing unsafe templates), dangerous interpolation contexts and unsafe URLs fail, and a failed render does not return a partial result. Applications requiring user-authored rich HTML must introduce a separately selected, vetted sanitizer with an explicit allowlist policy before rendering or publication; that capability is outside this PoC.

**Production limitation:** The HTML context detector remains a constrained lexical recognizer rather than a complete HTML parser. The project remains experimental and is not approved as a production security boundary.
