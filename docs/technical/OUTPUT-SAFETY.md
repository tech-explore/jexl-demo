# Rendering Output Safety — Technical Reference

- **Documentation story:** JEXL-DOC-001.6 — Technical Documentation
- **Project version inspected:** `0.8.0`
- **Status:** Current implementation and caller-contract reference

## 1. Purpose

This document records the supported rendering output APIs, dynamic-value encoding behavior and security limitations implemented by the renderer. It consolidates the current implementation facts from the earlier JEXL-005 output-safety policy and output-safety report. Those story records remain useful historical evidence; this document is the current technical reference.

The renderer supports plain-text output and a deliberately limited HTML interpolation contract. It does not implement HTML sanitization or general-purpose safe rendering for arbitrary markup, CSS, JavaScript, XML or other formats.

## 2. Select the output API for the destination

| API | Behavior | Caller requirement |
|---|---|---|
| `render(template, context)` | Legacy behavior; dynamic values are inserted without HTML escaping | Do not treat the result as HTML-safe |
| `renderPlainText(template, context)` | Preserves literal and dynamic text without HTML interpretation or escaping | Publish/transport as plain text with an appropriate media type and charset |
| `renderHtml(template, context)` | Encodes dynamic interpolations for the detected supported HTML context | Use only with trusted, reviewed static template source and supported interpolation positions |

The legacy `render(...)` method remains equivalent to the plain-text rendering behavior for backward compatibility. Choosing `renderHtml(...)` does not sanitize the template source.

## 3. HTML interpolation behavior

`HtmlOutputEncoder` detects the destination context from the literal template prefix immediately before each dynamic expression. The supported contexts and transformations are:

| Context | Dynamic-value behavior |
|---|---|
| HTML text node | Encodes `&`, `<` and `>` |
| Quoted ordinary attribute | Encodes `&`, `<`, `>`, double quote, apostrophe and backtick |
| Quoted URL attribute | Validates the URL value, then applies quoted-attribute encoding |

The URL attribute names recognized by the implementation are `href`, `src`, `action`, `formaction` and `xlink:href`. Explicit URI schemes are limited to `http`, `https` and `mailto`. Relative references are accepted. Empty values, values containing whitespace/control characters, protocol-relative URLs and invalid URI syntax are rejected.

The scheme check is not a destination host allowlist, redirect policy or SSRF defense. Applications with destination-trust requirements must apply their own host and destination policy.

## 4. Rejected interpolation contexts

Dynamic interpolation is rejected in:

- script and style element content;
- HTML comments;
- event-handler attributes (attribute names beginning with `on`);
- `style` attributes;
- unquoted attribute values; and
- unsupported or unrecognized attribute positions.

There is no raw-dynamic-HTML escape hatch. A rejected interpolation does not fall back to inserting the unencoded value.

## 5. Encoding is not sanitization

Output encoding treats a dynamic value as data and escapes characters for a supported destination context. Sanitization is a separate operation that parses markup and applies a policy to permitted elements, attributes and destinations. The renderer does not implement sanitization.

Static template markup is preserved as authored. Consequently:

- template source must be controlled, trusted and reviewed;
- static script elements, event-handler attributes or other dangerous markup are not removed by `renderHtml(...)`;
- dynamic values are encoded or rejected, not converted into trusted markup; and
- the renderer must not be used as a sanitizer for user-authored rich HTML.

The HTML context detector is a constrained lexical recognizer, not a complete HTML5 parser. Complex or malformed markup and contexts requiring full parser awareness are outside the supported contract. A production-grade rich-HTML requirement needs a separately selected and vetted parser/sanitizer and an explicit allowlist policy.

## 6. Output length and failure behavior

The renderer's bounded output writer enforces `maxRenderedOutputLength` against cumulative Java string length. The limit is not an encoded-byte limit. A failed render raises an exception and does not return a successful partial result.

Relevant failures include:

- `IllegalArgumentException` for unsupported HTML interpolation contexts or rejected URL values;
- `RenderedOutputLimitException` when cumulative output exceeds the configured maximum; and
- the normal expression, directive, iteration, timeout and executor failures described in [Resource Controls](RESOURCE-CONTROLS.md).

A successful `renderHtml(...)` call means the supported dynamic interpolation contexts were encoded according to this implementation. It does not certify the static template, the complete HTML document, downstream browser behavior or the safety of a destination host.

## 7. Regression coverage

The implementation is covered by:

- `HtmlOutputEncodingTest` — text-node and quoted-attribute encoding, URL scheme checks, unsupported contexts and legacy compatibility;
- `PlainTextOutputHandlingTest` — preservation of markup-like characters, LF/CRLF, trailing newlines and legacy equivalence; and
- `OutputSanitizationBoundaryTest` — distinction between dynamic encoding and sanitization, trusted static markup, rejected contexts/URLs and failed-render behavior.

Run `mvn clean test` in an environment with Maven and project dependencies available. Maven was not installed in the documentation preparation environment; no fresh Maven test-suite pass is claimed here.

## 8. Related documentation

- [Architecture Execution Model](../architecture/EXECUTION-MODEL.md)
- [Security Architecture](../architecture/SECURITY-ARCHITECTURE.md)
- [Resource Controls](RESOURCE-CONTROLS.md)
- [Historical JEXL-005 output-safety policy](../JEXL-005-T01-Supported-Content-Formats-and-Output-Safety-Policy.md)
- [Historical JEXL-005 output-safety report](../OUTPUT-SAFETY-REPORT.md)
