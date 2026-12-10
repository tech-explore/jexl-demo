# Expression Language and Resource-Control Glossary

**Project:** JEXL Demo  
**Baseline:** 0.4.0  
**Target release:** 0.5.0  
**Status:** Living terminology reference

This glossary defines terms as they are used in this standalone demo. Where a term has a broader meaning in language theory or Apache Commons JEXL, the definition below is scoped to this project's implementation.

| Term | Definition in this project |
|---|---|
| **Expression language** | A small language for writing values, calculations, comparisons and conditional logic that the application evaluates at runtime. |
| **JEXL** | Apache Commons JEXL, the Java expression-language engine used by this demo. |
| **Expression** | A source-text fragment submitted to JEXL for evaluation, for example `priority == 'HIGH' ? 'Urgent' : 'Normal'`. |
| **Expression source** | The original character sequence representing an expression, before compilation or evaluation. |
| **Template** | Text that may contain literal content and expression placeholders. This demo recognizes placeholders in the form `${...}`. |
| **Template rendering** | The process of finding expression placeholders, evaluating each expression against a context, and combining the results with literal template text. |
| **Literal text** | Template content that is copied to the output without expression evaluation. |
| **Compilation** | Parsing expression source and creating an executable JEXL expression representation. Compilation does not, by itself, mean the expression has been evaluated. |
| **Evaluation / execution** | Running a compiled expression against a context to obtain a result. In this project, the term *evaluation* is preferred for the JEXL operation; *execution* is also used for the bounded worker lifecycle. |
| **JexlEngine** | The Apache Commons JEXL engine instance responsible for creating and evaluating expressions under its configured permissions, sandbox and language settings. |
| **JexlContext / MapContext** | The variable environment supplied to an expression. The renderer creates a fresh `MapContext` for each render operation. |
| **Rendering context** | This project's `RenderingContext`: an immutable, bounded snapshot of caller-supplied variables accepted by the renderer. It is distinct from the JEXL `JexlContext` used during evaluation. |
| **Variable** | A named value made available to an expression through its context, such as `priority` or `recipientName`. |
| **Value** | Data associated with a variable or returned by an expression. This demo accepts a restricted set of scalar values and recursively frozen maps/lists at the input boundary. |
| **Scalar** | A single non-container value, such as a string, boolean or supported numeric value. |
| **Operator** | A language token that performs an operation, such as `+`, `==`, `&&` or the conditional operator `?:`. |
| **Function / method invocation** | A call that executes a named operation. The deny-all sandbox is intended to prevent arbitrary Java method access; permitted capabilities must be explicitly designed and tested. |
| **Namespace** | A JEXL mechanism for grouping or resolving callable functions. Unapproved namespace resolution is part of the security test scope. |
| **Property access** | Reading a named property from an object or map-like value. This demo's current sandbox denies general object/property access rather than enabling arbitrary JavaBean access. |
| **Collection** | A container of multiple values, such as a Java `List` or `Map`. Accepted context collections are size/depth bounded and defensively copied. |
| **Resource** | A finite computing or data capacity consumed by processing: CPU time, heap memory, threads, queue slots, input size, collection entries, or output space. |
| **Resource limit** | A configured maximum or boundary intended to constrain consumption of a particular resource. A configured value is not proof of enforcement; enforcement requires a corresponding check and test. |
| **Input limit** | A boundary checked before expression compilation or context acceptance, such as maximum source length, variable count, string length, collection size or nesting depth. |
| **Expression complexity** | A structural approximation of how elaborate an expression is. This demo currently uses lexical token, operator and delimiter-nesting counts; these are not an exact measure of computational cost. |
| **Nesting depth** | The number of nested containers or delimiters at a point in the input. Context nesting and expression delimiter nesting are separate limits. |
| **Rendered output** | The final string produced by combining literal template segments and evaluated expression results. |
| **Output-size limit** | The maximum final rendered string length. In this demo, length is measured using Java `String.length()` (UTF-16 code units). |
| **Deadline / timeout** | A maximum period the caller waits for an evaluation result. A caller timeout does not prove that the underlying computation has stopped. |
| **Cancellation request** | A request to cancel a submitted task. The executor uses `Future.cancel(true)`, which requests interruption of the worker thread. |
| **Interruption** | Java's cooperative thread-cancellation signal. Code must observe or respond to interruption; Java does not forcibly terminate arbitrary code when interrupted. |
| **Worker** | A background thread that runs an evaluation task outside the caller thread. |
| **Concurrency** | The number of evaluation tasks allowed to run at the same time. This project bounds it using a configured worker capacity. |
| **Queue capacity** | The number of submitted tasks that may wait for a worker. The executor uses a bounded internal hand-off buffer, while a semaphore limits active plus queued operations to the configured concurrency capacity. When all admission permits are held, new work is rejected. |
| **State isolation** | Preventing one render/evaluation from observing or changing another render's variables or caller-owned mutable input data. |
| **Defensive copy / immutable snapshot** | A copied representation that does not retain mutable references to caller-owned maps/lists. This project freezes supported nested collections and exposes unmodifiable structures. |
| **Sandbox** | The JEXL access-control configuration restricting which classes, methods, properties or other Java capabilities expressions may reach. |
| **Deny-all configuration** | The current restrictive baseline using `JexlPermissions.NONE` and `JexlSandbox(false)`, with no general Java object/method access granted. |
| **Process isolation** | Running evaluation in a separate operating-system process so the supervising application can apply process-level CPU/memory limits and terminate/restart the worker process. This demo does not implement process isolation. |
| **Fail-closed rejection** | Rejecting new work when the executor cannot safely accept it, rather than creating unbounded threads or queueing work without a defined limit. |

## Related distinctions

- **Expression vs. template:** an expression is the evaluable fragment; a template is the surrounding text plus zero or more expression placeholders.
- **Compilation vs. evaluation:** compilation prepares an expression; evaluation runs it against a context.
- **Rendering context vs. JEXL context:** the former is the project's validated immutable input snapshot; the latter is the per-render variable environment passed to JEXL.
- **Resource limit vs. resource guarantee:** a configured limit may bound one dimension while leaving other dimensions uncontrolled. For example, output length does not establish a heap ceiling.
- **Timeout vs. termination:** the caller can time out while a non-cooperative worker continues running.
- **Concurrency limit vs. CPU/memory isolation:** limiting worker count bounds simultaneous tasks in this process, but does not impose hard per-task CPU or memory ceilings.
