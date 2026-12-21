# 05 — Security and Trust Boundaries

## Purpose

Separate the consuming application's identity/data responsibilities from the JEXL engine restrictions and the renderer's constrained output behavior.

## Mermaid diagram

```mermaid
flowchart LR
    subgraph HOST[Host application trust boundary]
        AUTHN[Authenticate caller]
        TENANT[Resolve tenant from trusted server-side state]
        AUTHZ[Authorize template and data access]
        DATA[Retrieve and minimize permitted values]
        TEMPLATE[Govern and trust static template source]
        CONTEXT[Construct RenderingContext from supported values]
        AUTHN --> TENANT --> AUTHZ --> DATA --> CONTEXT
        TEMPLATE --> CONTEXT
    end

    subgraph JEXL[JEXL Demo in-process boundary]
        VALIDATE[Validate template and expression limits]
        ENGINE["Restricted JEXL Engine<br/>JexlPermissions.NONE<br/>JexlSandbox(false)"]
        COMPILE[ExpressionCompiler and bounded cache]
        EVAL[Evaluate with request-specific MapContext]
        RENDER[ExpressionTemplateRenderer]
        ENCODER[HtmlOutputEncoder for renderHtml only]
        CONTEXT --> VALIDATE --> RENDER
        ENGINE --> COMPILE --> EVAL
        RENDER --> COMPILE
        RENDER --> EVAL
        RENDER --> ENCODER
    end

    subgraph OUTPUT[Host output and transport boundary]
        MODE{Selected rendering API}
        HTML[HTML output with supported dynamic-context encoding]
        TEXT[Plain text output without HTML escaping]
        TRANSPORT[Host selects correct media type, charset and delivery policy]
        MODE --> HTML --> TRANSPORT
        MODE --> TEXT --> TRANSPORT
    end

    TEMPLATE --> RENDER
    ENCODER --> MODE
    RENDER --> MODE
```

## Interpretation

### Host application boundary

The host application is responsible for authentication, trusted tenant resolution, authorization, tenant-aware data access, data minimization and template governance. None of these controls is implemented by the renderer. The host must not treat a client-supplied tenant identifier as proof of tenant identity.

### JEXL engine boundary

`RestrictedJexlEngine.create()` configures `JexlPermissions.NONE` and `new JexlSandbox(false)`, with strict mode enabled, silent mode disabled and debug mode disabled. No class, property or method allowlist is configured. These settings are defense-in-depth restrictions, not a certified or complete JVM sandbox.

`RenderingContext` accepts supported scalar, map and list values, snapshots supported collections and rejects unsupported application objects. The compiler applies source-length and lexical complexity checks. These controls do not replace host authorization or operating-system isolation.

### Output boundary

- `renderHtml(...)` detects the supported dynamic interpolation context and encodes dynamic values for HTML text nodes or quoted attribute values. URL attributes receive the implemented scheme/URI checks.
- Dynamic expressions in script/style content, HTML comments, event-handler attributes, style attributes and unsupported attribute positions are rejected.
- Static template markup is preserved and is not sanitized. The HTML detector is a constrained lexical recognizer, not a complete HTML parser or sanitizer.
- `render(...)` and `renderPlainText(...)` do not HTML-escape dynamic values. The host must transport plain-text output as plain text and must not relabel it as trusted HTML.

## Implementation references

- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RestrictedJexlEngine.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/RenderingContext.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionCompiler.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/ExpressionTemplateRenderer.java`
- `src/main/java/org/xplore/bluesky/poc/notification/rendering/HtmlOutputEncoder.java`

## Related tests

- `RestrictedJexlEngineTest`
- `SecurityRegressionBaselineTest`
- `ContextObjectExposureRestrictionsTest`
- `HtmlOutputEncodingTest`
- `HtmlUntrustedInputContextTest`
- `OutputSanitizationBoundaryTest`

## Related documentation

- [Security architecture](../SECURITY-ARCHITECTURE.md)
- [Output safety](../../technical/OUTPUT-SAFETY.md)
- [Tenant isolation](../../technical/TENANT-ISOLATION.md)
