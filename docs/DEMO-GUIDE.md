# Demo Guide

## What is JEXL?

Apache Commons JEXL is an expression language for evaluating expressions against a context of named values. This demo uses it to illustrate calculations and simple rule decisions without coupling examples to a particular business domain.

## Run modes

Run the examples once:

```bash
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo
```

Start interactive mode:

```bash
mvn exec:java -Dexec.mainClass=org.xplore.bluesky.poc.jexl.demo.JexlExpressionDemo -Dexec.args=--interactive
```

Interactive mode prints the complete expression catalog and all predefined variables at startup. Enter an expression at the `jexl>` prompt. The following commands are available:

| Command | Action |
|---|---|
| `:help` | Show the expression catalog and commands |
| `:examples` | Show the supported example expressions |
| `:vars` | Show predefined variable names, values and types |
| `:q` or `:quit` | Exit interactive mode |

Expressions can be copied from the catalog and modified. They are evaluated against the displayed predefined scalar variables. An expression that refers to an unknown variable may evaluate to `null` or be rejected depending on the expression and engine configuration.

## Expression catalog

| Pattern | Example | Purpose |
|---|---|---|
| Arithmetic | `unitPrice * quantity` | Calculate a value |
| Comparison | `temperature >= lowerLimit && temperature <= upperLimit` | Check a range |
| Conditional | `score >= passMark ? 'PASS' : 'REVIEW'` | Select a result |
| Boolean logic | `isActive && attempts < maximumAttempts` | Combine conditions |
| String equality | `region == 'EU' && currency == 'EUR'` | Compare strings |
| String composition | `firstName + ' ' + lastName + ' (' + region + ')'` | Build a string |
| Regex matching | `reference =~ '^ORD-[0-9]{4}-[0-9]{4}$'` | Validate a string pattern |
| Combined rule | `enabled && status == 'ACTIVE' && code =~ '^INV-[0-9]{4}$' ? 'Accepted' : 'Review'` | Combine booleans, equality, regex and conditional logic |
| Numeric calculation | `(subtotal - discount) * taxRate` | Combine arithmetic operations |

## Evaluation model

1. The application creates the restricted JEXL engine.
2. It creates a context containing predefined scalar values.
3. JEXL parses the expression.
4. The engine evaluates the expression against that context.
5. The demo prints the result or the rejection.

## Security demonstration

The demo deliberately attempts class introspection and instance method calls. These should be denied by the configured sandbox. A denial demonstrates only that particular path under the tested JEXL version and configuration; it is not a general proof of sandbox completeness.

## Scope boundary

This is a console demonstration and a controlled technical PoC. It is not a production rule engine, template editor, expression authoring service, or hardened execution environment.
