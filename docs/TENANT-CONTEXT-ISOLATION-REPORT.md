# Tenant Context Isolation Report
## 1. Purpose
This report documents the tenant-context isolation behaviour implemented and verified in the JEXL rendering proof of concept.
The objective is to ensure that request-specific rendering values remain independent when compiled expressions and the rendering infrastructure are reused.
This is an in-process isolation capability. It is not a complete multi-tenant security implementation.
## 2. Implementation Overview
The implementation separates three concerns:
1. Compiled expression reuse through `ExpressionCompiler`.
2. Evaluation-specific values through independent JEXL `MapContext` instances.
3. Rendering input snapshots through `RenderingContext`.
### 2.1 RenderingContext
`RenderingContext` provides an immutable, bounded input boundary.
Its public constructors are:
```javascript
new RenderingContext(Map<String, ?> values);

new RenderingContext(
    Map<String, ?> values,
    ResourceControlConfig config
);
```
The one-argument constructor uses `ResourceControlConfig.DEFAULT`.
The implementation defensively copies supported input values and recursively freezes nested maps and lists. It rejects unsupported application objects and enforces configured limits for context variables, string lengths, collection sizes and nesting depth.
### 2.2 Evaluation Context Isolation
A compiled expression can be evaluated using separate `MapContext` instances.
The regression test `sharedCompiledExpressionDoesNotShareEvaluationContextBetweenTenants` verifies that tenant-specific values supplied through independent evaluation contexts do not become shared expression state.
### 2.3 Concurrent Rendering
`sharedRendererKeepsConcurrentTenantContextsIndependent` verifies concurrent rendering through one shared `ExpressionTemplateRenderer`.
Each of the eight concurrent tasks creates its own `RenderingContext`, containing independent tenant, principal and scope values.
The expected result is that every task receives output containing only its own supplied values.
### 2.4 Compiler Cache Isolation
`separateCompilersDoNotShareCacheEntries` verifies that separate `ExpressionCompiler` instances maintain independent compiled-expression cache entries.
## 3. Isolation Guarantees
The implementation and regression coverage establish the following:
- Rendering operations can use independent input contexts.
- `RenderingContext` provides an immutable snapshot of supported input values.
- A compiled expression can be reused with independent evaluation contexts.
- Concurrent rendering operations through a shared renderer retain independent input values.
- Separate compiler instances maintain separate caches.
## 4. Security Boundaries
The implementation does not provide:
- Authentication or tenant identity verification.
- Role-based or attribute-based authorization.
- Tenant-aware database access.
- Automatic propagation of tenant context across services.
- Distributed tenant isolation across application instances.
The host application must authenticate requests, resolve tenant identity from trusted server-side information, authorize access and supply only permitted rendering values.
The restricted JEXL engine and sandbox remain responsible for restricting expression capabilities. Context isolation does not replace sandboxing or application authorization.
## 5. Regression Coverage
The following test methods provide the tenant-context isolation regression coverage:
| Test method | Purpose |
| --- | --- |
| `sharedCompiledExpressionDoesNotShareEvaluationContextBetweenTenants` | Verifies independent evaluation values with one reused compiled expression. |
| `sharedRendererKeepsConcurrentTenantContextsIndependent` | Verifies eight concurrent rendering operations with independent `RenderingContext` instances. |
| `separateCompilersDoNotShareCacheEntries` | Verifies independent caches across compiler instances. |
Test class:
`TenantContextIsolationTest`
## 6. Conclusion
The JEXL rendering implementation separates compiled expression reuse from request-specific evaluation data and rendering inputs.
The regression tests verify independent evaluation contexts, concurrent rendering isolation and compiler cache separation.
The capability is suitable as an in-process isolation foundation for host applications, provided that authentication, authorization, tenant-aware data access and other application-level security responsibilities are implemented outside the rendering component.