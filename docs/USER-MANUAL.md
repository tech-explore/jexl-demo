# JEXL Expression Demo — User Manual

**Project version:** `0.8.0`  
**Status:** Incremental manual; HTML rendering instructions are provisional until JEXL-005-T02 passes project-owner verification.

## 1. Purpose

This manual explains how to build, run, and use the standalone JEXL Expression Demo. The project is an experimental Java 21/Maven proof of concept. It is independent of the Clinical MVP Platform and is not approved for production use.

## 2. Prerequisites

- Java Development Kit 21
- Maven 3.9 or later
- Internet access for the first Maven dependency-resolution run

Verify the tools:

```bash
java -version
mvn -version
```

## 3. Build and test

From the `jexl-demo` project root:

```bash
mvn clean test
```

A successful Maven exit code indicates that the current automated test suite passed in that environment. Review test output and retain it as task evidence.

## 4. Run the console demo

Run the fixed demonstration examples:

```bash
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```

Start the interactive prompt:

```bash
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```

The interactive prompt exposes a fixed set of simple values. Enter `:q` to exit.

## 5. Template rendering API

The rendering API is `ExpressionTemplateRenderer` in package:

`org.xplore.bluesky.poc.notification.rendering`

Create the renderer using the restricted engine and supply a `RenderingContext` containing supported scalar/data values. The context boundary rejects arbitrary application objects and creates a defensive snapshot.

### 5.1 Plain-text rendering

Use `renderPlainText(template, context)` to make the intended output format explicit. The legacy `render(template, context)` method remains backward-compatible and has the same plain-text behavior. Plain-text rendering preserves dynamic values literally, including `<`, `>`, `&`, quotes, markup-looking strings, and newline characters. It does not HTML-encode values.

When returning or displaying this output, the caller must use a plain-text content type such as `text/plain; charset=UTF-8`. Rendering alone cannot prevent a downstream client from interpreting a string as HTML if the caller embeds it in an HTML document or labels it as `text/html`. If HTML is intended, use `renderHtml(...)` instead.

### 5.2 HTML rendering

Use `renderHtml(template, context)` when the intended output is HTML. This method retains static template markup and encodes dynamic interpolations for the detected text-node or quoted-attribute context.

Example template:

```html
<p>Hello ${recipientName}</p>
<a href="${targetUrl}" title="${linkTitle}">Open</a>
```

Example values:

- `recipientName`: `<script>alert(1)</script>`
- `targetUrl`: `https://example.test/account?a=1&b=2`
- `linkTitle`: `Account "details"`

The HTML renderer emits the recipient value as text, encodes attribute characters, and validates URL syntax/scheme before attribute encoding.

### 5.3 Unsupported HTML interpolation

Dynamic interpolation is rejected in:

- Unquoted attributes
- Script and style content
- HTML comments
- Unsupported tag/markup positions

Do not interpolate untrusted values into JavaScript, CSS, event-handler attributes, SVG, or raw HTML. Static template markup must come from a trusted and governed source.

### 5.4 Untrusted values and conditional sections

Treat every dynamic context value as untrusted unless the application has an independent reason to trust it. In HTML mode, dynamic values in supported text-node and quoted-attribute positions are encoded for that position. URL attributes additionally undergo the renderer's URI syntax and scheme checks. The same rules apply when an interpolation appears inside a selected `$$if`/`$$else` branch; conditional selection does not make a value trusted.

For example, a conditional branch may contain ordinary HTML markup and a dynamic value:

```text
$$if (showDetails)
<p title="${detail}">${detail}</p>
$$else
<p>Details unavailable</p>
$$endif
```

The `detail` value is encoded independently in the title attribute and text node. URL attributes in conditional branches remain subject to URL validation. An unsafe URL or an unsupported interpolation context fails rendering; callers should handle that failure without returning partially rendered content. Do not use conditional directives to place dynamic values into JavaScript, CSS, event-handler attributes, unquoted attributes, comments, or raw HTML.


### 5.5 Encoding is not sanitization

`renderHtml(...)` encodes dynamic values for supported HTML contexts; it does not sanitize HTML markup. The renderer does not provide a limited-HTML mode or an HTML allowlist. Static markup in the template is preserved exactly, including potentially dangerous elements or attributes. Consequently, template source must be trusted, reviewed, and protected from untrusted modification.

Dynamic expressions in unsupported contexts (including script, event-handler, and style-attribute contexts) are rejected. Unsafe URL schemes are rejected rather than rewritten. If an application needs to accept user-authored rich HTML, it must use a separately selected and vetted HTML sanitizer with an explicit allowlist before that markup is trusted. This capability is outside the demo's scope.

If rendering fails, treat the entire render as failed and do not publish any partial content. The renderer returns a complete string only after successful rendering.

## 6. Template composition

The renderer supports `${...}` and `#{...}` expressions, conditional sections, and bounded list iteration. The supported conditional syntax is:

```text
$$if (enabled)
Hello ${recipientName}
$$else
Not enabled
$$endif
```

The supported iteration syntax is:

```text
$$for (var item : items)
${item}
$$endfor
```

Nested conditionals and iterations are supported within the renderer's configured limits. Unsupported directives and external template includes are rejected.

## 7. Security guidance

- Use the restricted JEXL engine configuration; do not replace it with a permissive engine.
- Do not expose arbitrary application objects through `RenderingContext`.
- Do not treat `render(...)` as HTML-safe. Use `renderHtml(...)` for HTML output.
- Do not treat output encoding as sanitization or as validation of trusted static template source.
- URL scheme validation is not a host allowlist or a complete destination-trust policy.
- The demo's in-process resource controls are not a hard operating-system CPU or memory boundary.
- Do not use this experimental project as a production security boundary.

## 8. Troubleshooting

| Symptom | Check |
| --- | --- |
| Maven dependency resolution fails | Check network access and Maven repository configuration |
| Tests fail | Review the first failing test and its assertion; rerun `mvn clean test` after changes |
| Expression rejected | Check expression syntax, complexity limits, and the restricted JEXL feature profile |
| Rendering rejected | Check missing values, malformed directives, iteration/output limits, and unsupported HTML interpolation contexts |
| URL rejected | Check URI syntax, whitespace/control characters, and the permitted URL schemes |

## 9. Related documentation

- `README.md` — project overview and quick start
- `docs/TEST-PLAN.md` — consolidated test plan and task evidence
- `docs/OUTPUT-SAFETY-REPORT.md` — JEXL-005 output-safety implementation report
- `docs/SECURITY-THREAT-MODEL.md` — security assumptions and limitations
- `docs/RESOURCE-CONTROL-DESIGN.md` — execution and input/output limits
- `RELEASE-NOTES.md` — release history and exact file-change inventories

### 