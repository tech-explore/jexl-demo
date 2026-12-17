# Expression Language and Resource-Control Glossary
**Project:** JEXL Demo
**Status:** Living terminology reference
This glossary defines terms as they are used in this standalone demo. Where a term has a broader meaning in language theory or Apache Commons JEXL, the definition below is scoped to this project's implementation.
## Glossary
| Term | Definition in this project |
| --- | --- |
| **Expression language** | A language for expressing values, calculations, comparisons and conditional logic that an application evaluates at runtime. |
| **JEXL** | Apache Commons JEXL, the Java expression-language engine used by this demo. |
| **Expression** | A source-text fragment submitted to JEXL for validation, compilation or evaluation, for example `priority == 'HIGH' ? 'Urgent' : 'Normal'`. |
| **Expression source** | The original character sequence representing an expression, before validation, compilation or evaluation. |
| **Template** | Text containing literal content, expression placeholders and supported control directives. |
| **Template expression placeholder** | An expression embedded in template text. This renderer supports `${...}` and `#{...}` forms. Both are evaluated using the restricted JEXL engine. |
| **Template directive** | A supported control instruction used to structure template rendering. The current implementation supports `$$if`, `$$else`, `$$endif`, `$$for` and `$$endfor`. |
| **Conditional section** | A template section selected according to the result of a JEXL condition, using the supported conditional directives. |
| **Iteration section** | A template section rendered for the elements of a collection using the supported `$$for` and `$$endfor` directives. Iteration is subject to the configured aggregate template-iteration limit. |
| **Template rendering** | The process of parsing a template, evaluating its expression placeholders and directives against rendering values, and combining the results with literal template content. |
| **Literal text** | Template content copied to the output without expression evaluation. |
| **Expression validation** | Checking expression source length, lexical complexity and JEXL syntax without evaluating the expression. Validation does not populate the compiled-expression cache. |
| **Compilation** | Creating an executable JEXL expression representation from validated expression source. Compilation does not, by itself, mean the expression has been evaluated. |
| **Compiled expression** | The reusable JEXL expression representation produced by the compiler. It contains the compiled expression, not request-specific or tenant-specific evaluation data. |
| **Expression compiler** | This project's `ExpressionCompiler`, the centralized component responsible for expression validation, compilation and compiled-expression cache access. |
| **Compiled-expression cache** | A bounded, compiler-instance-local cache of compiled JEXL expressions keyed by their exact source text. The default capacity is 256; a capacity of zero disables caching. Cache access and compilation are synchronized. |
| **Cache hit / cache miss** | A cache hit occurs when the requested expression source has a compiled entry. A cache miss requires the compiler to create the compiled expression before returning it. |
| **Evaluation** | Running a compiled expression against a JEXL context to obtain a result. This term is preferred for the JEXL operation. |
| **Execution** | The broader lifecycle of processing a submitted rendering task, including worker scheduling, waiting, timeout handling and cancellation. |
| **JexlEngine** | The Apache Commons JEXL engine instance responsible for creating expressions and evaluating them under its configured permissions, sandbox and language settings. |
| **JexlContext / MapContext** | The variable environment supplied to a JEXL expression. The renderer creates a fresh `MapContext` for each expression evaluation and copies the current rendering values into it. |
| **Rendering context** | This project's `RenderingContext`: an immutable, bounded snapshot of caller-supplied variables accepted by the renderer. It is distinct from the JEXL `JexlContext` created for expression evaluation. |
| **Variable** | A named value made available to an expression through its context, such as `priority` or `recipientName`. |
| **Value** | Data associated with a variable or returned by an expression. The input boundary accepts a restricted set of scalar values and supported nested maps/lists. |
| **Scalar** | A single non-container value, such as a string, boolean or supported numeric value. |
| **Operator** | A language token that performs an operation, such as `+`, `==`, `&&` or the conditional operator `?:`. |
| **Function / method invocation** | A call that executes a named operation. The restrictive engine configuration is intended to prevent arbitrary Java method access. Any additional callable capability must be explicitly designed, permitted and tested. |
| **Namespace** | A JEXL mechanism for grouping or resolving callable functions. Unapproved namespace resolution is part of the security boundary and must not be enabled implicitly. |
| **Property access** | Reading a named property from an object or map-like value. The deny-all sandbox configuration does not grant general JavaBean or arbitrary object-property access. |
| **Collection** | A container of multiple values, such as a Java `List` or `Map`. Accepted context collections are bounded by configured size and nesting limits and defensively copied. |
| **Resource** | A finite computing or data capacity consumed by processing: CPU time, heap memory, threads, queue slots, input size, collection entries or output space. |
| **Resource limit** | A configured maximum or boundary intended to constrain consumption of a particular resource. A configured value is not proof of enforcement; enforcement requires a corresponding check and test. |
| **Input limit** | A boundary checked before expression compilation or context acceptance, such as maximum source length, variable count, string length, collection size or nesting depth. |
| **Expression complexity** | A structural approximation of how elaborate an expression is. This demo uses lexical token, operator and delimiter-nesting counts; these are not an exact measure of computational cost. |
| **Nesting depth** | The number of nested containers or delimiters at a point in the input. Context nesting and expression delimiter nesting are separate limits. |
| **Rendered output** | The final string produced by combining literal template segments and evaluated expression results. |
| **Output-size limit** | The maximum final rendered string length. In this demo, length is measured using Java `String.length()` (UTF-16 code units). |
| **HTML output encoding** | Context-sensitive encoding applied to supported dynamic values by the HTML rendering path. It is not a general-purpose HTML sanitizer, and static template markup remains trusted input. |
| **Deadline / timeout** | A maximum period the caller waits for a submitted rendering operation to complete. A caller timeout does not prove that the underlying computation has stopped. |
| **Cancellation request** | A request to cancel a submitted task. The executor uses `Future.cancel(true)`, which requests interruption of the worker thread. |
| **Interruption** | Java's cooperative thread-cancellation signal. Code must observe or respond to interruption; Java does not forcibly terminate arbitrary code when interrupted. |
| **Worker** | A background thread that runs a submitted rendering operation outside the caller thread. |
| **Concurrency** | The number of admitted rendering operations allowed to be in progress at the same time. This project bounds admission using a configured semaphore capacity. |
| **Queue capacity** | The executor's internal hand-off buffer is bounded, but it does not increase the configured admission capacity. The semaphore limits admitted in-flight operations; when all permits are held, new work is rejected. |
| **State isolation** | Preventing one render/evaluation from observing or changing another render's variables or caller-owned mutable input data. |
| **Defensive copy / immutable snapshot** | A copied representation that does not retain mutable references to caller-owned maps/lists. This project freezes supported nested collections and exposes unmodifiable structures. |
| **Sandbox** | The JEXL access-control configuration restricting which classes, methods, properties or other Java capabilities expressions may reach. |
| **Deny-all configuration** | The current restrictive baseline using `JexlPermissions.NONE` and `JexlSandbox(false)`, with no general Java object/method access granted. This is a defense-in-depth restriction, not a complete JVM sandbox. |
| **Process isolation** | Running evaluation in a separate operating-system process so the supervising application can apply process-level CPU/memory limits and terminate or restart the worker process. This demo does not implement process isolation. |
| **Fail-closed rejection** | Rejecting new work when the executor cannot safely accept it, rather than creating unbounded threads or queueing work without a defined limit. |
## Related distinctions
- **Expression vs. template:** an expression is the evaluable fragment; a template combines literal text, expression placeholders and supported control directives.
- **Validation vs. compilation:** validation checks expression limits and syntax without evaluating the expression or populating the cache. Compilation creates a reusable executable expression.
- **Compilation vs. evaluation:** compilation prepares an expression; evaluation runs it against a JEXL context.
- **Compiled expression vs. evaluation context:** a compiled expression can be reused, but each evaluation receives a new `MapContext` containing the current rendering values.
- **Rendering context vs. JEXL context:** the former is the project's validated immutable input snapshot; the latter is the per-expression variable environment passed to JEXL.
- **Cache reuse vs. state reuse:** the compiled-expression cache retains compiled expressions, not request-specific variables, rendering contexts or evaluation state.
- **Template directives vs. JEXL expressions:** directives control template structure; expressions embedded in placeholders or directives are validated and evaluated by the restricted JEXL engine.
- **Resource limit vs. resource guarantee:** a configured limit may bound one dimension while leaving other dimensions uncontrolled. For example, output length does not establish a heap ceiling.
- **Timeout vs. termination:** the caller can time out while a non-cooperative worker continues running.
- **Concurrency limit vs. CPU/memory isolation:** limiting worker admission bounds simultaneous operations in this process, but does not impose hard per-task CPU or memory ceilings.
- **HTML encoding vs. HTML sanitization:** encoding supported dynamic values does not make arbitrary static template markup safe or sanitize an untrusted template.