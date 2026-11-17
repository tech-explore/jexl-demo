package org.xplore.bluesky.poc.jexl.demo;

import org.xplore.bluesky.poc.notification.rendering.RestrictedJexlEngine;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.MapContext;

/** Standalone, domain-neutral console demonstration of restricted JEXL expressions. */
public final class JexlExpressionDemo {
    private JexlExpressionDemo() { }

    private record Example(String title, String expression, Map<String, Object> variables) { }

    public static void main(String[] args) {
        JexlEngine engine = RestrictedJexlEngine.create();
        var examples = examples();
        System.out.println("\nApache Commons JEXL — Restricted Expression Demo");
        System.out.println("Java 21 | JEXL 3.7.1 | Experimental security profile\n");
        System.out.println("This demo evaluates expressions against simple values only.");
        System.out.println("It is not a production sandbox or a security certification.\n");

        if (args.length > 0 && "--interactive".equals(args[0])) {
            interactive(engine, examples);
            return;
        }

        int index = 1;
        for (Example example : examples) {
            System.out.printf("%n%d. %s%n", index++, example.title());
            System.out.println("   Expression: " + example.expression());
            System.out.println("   Variables : " + example.variables());
            evaluate(engine, example.expression(), example.variables());
        }

        System.out.println("\nSecurity probes (these should be rejected by the configured profile):");
        for (String expression : new String[] {
                "''.getClass()",
                "'demo'.toUpperCase()",
                "[1, 2, 3].size()"
        }) {
            System.out.println("   Expression: " + expression);
            evaluate(engine, expression, Map.of());
        }
        System.out.println("\nRun with --interactive to enter your own expressions.");
    }

    private static java.util.List<Example> examples() {
        return java.util.List.of(
                new Example("Arithmetic", "unitPrice * quantity", vars("unitPrice", 19.95, "quantity", 3)),
                new Example("Comparison", "temperature >= lowerLimit && temperature <= upperLimit",
                        vars("temperature", 22, "lowerLimit", 18, "upperLimit", 26)),
                new Example("Conditional expression", "score >= passMark ? 'PASS' : 'REVIEW'",
                        vars("score", 82, "passMark", 70)),
                new Example("Boolean logic", "isActive && attempts < maximumAttempts",
                        vars("isActive", true, "attempts", 2, "maximumAttempts", 5)),
                new Example("String comparison", "region == 'EU' && currency == 'EUR'",
                        vars("region", "EU", "currency", "EUR")),
                new Example("Multi-part string composition", "firstName + ' ' + lastName + ' (' + region + ')'",
                        vars("firstName", "Jordan", "lastName", "Lee", "region", "EU")),
                new Example("String pattern validation", "reference =~ '^ORD-[0-9]{4}-[0-9]{4}$'",
                        vars("reference", "ORD-2026-0042")),
                new Example("Combined string and business-rule expression",
                        "enabled && status == 'ACTIVE' && code =~ '^INV-[0-9]{4}$' ? 'Accepted' : 'Review'",
                        vars("enabled", true, "status", "ACTIVE", "code", "INV-4821")),
                new Example("Numeric calculation", "(subtotal - discount) * taxRate",
                        vars("subtotal", 120, "discount", 20, "taxRate", 1.2))
        );
    }

    private static Map<String, Object> vars(Object... pairs) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) values.put((String) pairs[i], pairs[i + 1]);
        return Map.copyOf(values);
    }

    private static Map<String, Object> interactiveVariables() {
        return vars(
                "unitPrice", 19.95, "quantity", 3,
                "temperature", 22, "lowerLimit", 18, "upperLimit", 26,
                "score", 82, "passMark", 70,
                "isActive", true, "attempts", 2, "maximumAttempts", 5,
                "region", "EU", "currency", "EUR",
                "firstName", "Jordan", "lastName", "Lee",
                "reference", "ORD-2026-0042",
                "enabled", true, "status", "ACTIVE", "code", "INV-4821",
                "subtotal", 120, "discount", 20, "taxRate", 1.2
        );
    }

    private static void evaluate(JexlEngine engine, String source, Map<String, Object> variables) {
        try {
            MapContext context = new MapContext();
            variables.forEach(context::set);
            Object result = engine.createExpression(source).evaluate(context);
            System.out.println("   Result    : " + result + " (" + (result == null ? "null" : result.getClass().getSimpleName()) + ")");
        } catch (RuntimeException exception) {
            System.out.println("   Rejected  : " + exception.getClass().getSimpleName()
                    + (exception.getMessage() == null ? "" : " — " + oneLine(exception.getMessage())));
        }
    }

    private static String oneLine(String message) {
        return message.replace('\n', ' ').replace('\r', ' ');
    }

    private static void interactive(JexlEngine engine, java.util.List<Example> examples) {
        Map<String, Object> variables = interactiveVariables();
        System.out.println("INTERACTIVE MODE — SUPPORTED EXPRESSION CATALOG");
        System.out.println("The following examples use the predefined variables shown below.");
        System.out.println("You can modify an expression, combine operators, or enter your own expression.\n");
        printCatalog(examples);
        System.out.println("\nAvailable variables:");
        variables.forEach((name, value) -> System.out.printf("  %-18s = %s (%s)%n",
                name, value, value.getClass().getSimpleName()));
        System.out.println("\nCommands: :help (show catalog), :vars (show variables), :examples (show expressions), :q (quit)");
        System.out.println("Only the predefined scalar variables are available; arbitrary Java objects are not exposed.");

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("\njexl> ");
                if (!scanner.hasNextLine()) break;
                String expression = scanner.nextLine().trim();
                if (expression.equals(":q") || expression.equals(":quit")) break;
                if (expression.equals(":help")) {
                    printCatalog(examples);
                    System.out.println("Commands: :help, :vars, :examples, :q");
                    continue;
                }
                if (expression.equals(":vars")) {
                    variables.forEach((name, value) -> System.out.printf("  %-18s = %s (%s)%n",
                            name, value, value.getClass().getSimpleName()));
                    continue;
                }
                if (expression.equals(":examples")) {
                    printCatalog(examples);
                    continue;
                }
                if (expression.isEmpty()) continue;
                evaluate(engine, expression, variables);
            }
        }
        System.out.println("Interactive session ended.");
    }

    private static void printCatalog(java.util.List<Example> examples) {
        System.out.println("Supported expression patterns (copy, modify, and evaluate):");
        int index = 1;
        for (Example example : examples) {
            System.out.printf("%n  %d) %s%n     %s%n", index++, example.title(), example.expression());
        }
    }
}
