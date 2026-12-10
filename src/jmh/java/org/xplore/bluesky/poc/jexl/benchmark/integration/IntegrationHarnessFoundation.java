package org.xplore.bluesky.poc.jexl.benchmark.integration;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import org.apache.commons.jexl3.JexlEngine;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.jexl.spring.JexlResourceProperties;
import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

/**
 * JEXL-007.4.3.1 foundation runner.
 *
 * <p>Starts the real Spring JEXL configuration, verifies its singleton infrastructure,
 * performs one plain-text smoke render, closes the context through Spring, and writes
 * a unique lifecycle/readiness report. It deliberately does not generate load.</p>
 */
public final class IntegrationHarnessFoundation {
  private static final DateTimeFormatter RUN_STAMP =
    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
  private static final String SMOKE_TEMPLATE = "${message}";
  private static final String SMOKE_MESSAGE = "JEXL-007.4.3.1-ready";

  private IntegrationHarnessFoundation() { }

  public static void main(String[] args) throws Exception {
    RunResult result = execute(Path.of("benchmark-results", "integration-load", "runs"));
    System.out.println("Integration harness status: " + result.status());
    System.out.println("Run ID: " + result.runId());
    System.out.println("Report: " + result.reportPath());
    if (!"SUCCESS".equals(result.status())) {
      throw new IllegalStateException("Integration harness foundation failed; see " + result.reportPath());
    }
  }

  static RunResult execute(Path reportRoot) throws IOException {
    String runId = RUN_STAMP.format(Instant.now()) + "-" + UUID.randomUUID().toString().substring(0, 8);
    Path runDirectory = reportRoot.resolve(runId);
    Files.createDirectories(runDirectory);

    Instant startedAt = Instant.now();
    long contextStartNanos = System.nanoTime();
    long contextStartupNanos = -1L;
    long beanResolutionNanos = -1L;
    long smokeRenderNanos = -1L;
    long shutdownNanos = -1L;
    int remainingRendererWorkerThreads = -1;
    int rendererCapacity = -1;
    long executionTimeoutMillis = -1L;
    int compilerCacheCapacity = -1;
    long compilationCountBefore = -1L;
    long compilationCountAfter = -1L;
    long cacheHitCountBefore = -1L;
    long cacheHitCountAfter = -1L;
    int smokeOutputLength = -1;
    String status = "FAILED";
    String failureType = null;
    String failureMessage = null;
    AnnotationConfigApplicationContext context = null;

    try {
      context = new AnnotationConfigApplicationContext(JexlSpringConfiguration.class);
      contextStartupNanos = System.nanoTime() - contextStartNanos;

      long beanStartNanos = System.nanoTime();
      JexlResourceProperties properties = context.getBean(JexlResourceProperties.class);
      ResourceControlConfig resourceConfig = context.getBean(ResourceControlConfig.class);
      JexlEngine engine = context.getBean(JexlEngine.class);
      ExpressionCompiler compiler = context.getBean(ExpressionCompiler.class);
      ExpressionTemplateRenderer renderer = context.getBean(ExpressionTemplateRenderer.class);
      rendererCapacity = resourceConfig.maxConcurrentEvaluations();
      executionTimeoutMillis = resourceConfig.executionTimeout().toMillis();
      compilerCacheCapacity = compiler.cacheCapacity();

      requireSame(context.getBean(ResourceControlConfig.class), resourceConfig,
        "ResourceControlConfig must be a Spring singleton");
      requireSame(context.getBean(JexlEngine.class), engine,
        "JexlEngine must be a Spring singleton");
      requireSame(context.getBean(ExpressionCompiler.class), compiler,
        "ExpressionCompiler must be a Spring singleton");
      requireSame(context.getBean(ExpressionTemplateRenderer.class), renderer,
        "ExpressionTemplateRenderer must be a Spring singleton");
      beanResolutionNanos = System.nanoTime() - beanStartNanos;

      compilationCountBefore = compiler.compilationCount();
      cacheHitCountBefore = compiler.cacheHitCount();
      long smokeStartNanos = System.nanoTime();
      String output = renderer.renderPlainText(
        SMOKE_TEMPLATE,
        new RenderingContext(Map.of("message", SMOKE_MESSAGE), resourceConfig));
      smokeRenderNanos = System.nanoTime() - smokeStartNanos;
      smokeOutputLength = output.length();
      if (!SMOKE_MESSAGE.equals(output)) {
        throw new IllegalStateException("Smoke rendering returned an unexpected output");
      }
      compilationCountAfter = compiler.compilationCount();
      cacheHitCountAfter = compiler.cacheHitCount();
      if (compilationCountAfter <= compilationCountBefore
          && cacheHitCountAfter <= cacheHitCountBefore) {
        throw new IllegalStateException("Smoke rendering did not exercise the shared compiler");
      }
      status = "SUCCESS";
    } catch (Throwable failure) {
      failureType = failure.getClass().getName();
      failureMessage = failure.getMessage();
    } finally {
      if (context != null) {
        long shutdownStartNanos = System.nanoTime();
        try {
          context.close();
        } catch (Throwable shutdownFailure) {
          status = "FAILED";
          if (failureType == null) {
            failureType = shutdownFailure.getClass().getName();
            failureMessage = shutdownFailure.getMessage();
          }
        } finally {
          shutdownNanos = System.nanoTime() - shutdownStartNanos;
          long threadCheckDeadline = System.nanoTime() + 2_000_000_000L;
          do {
            remainingRendererWorkerThreads = countRendererWorkerThreads();
            if (remainingRendererWorkerThreads == 0) break;
            try {
              Thread.sleep(10L);
            } catch (InterruptedException interrupted) {
              Thread.currentThread().interrupt();
              break;
            }
          } while (System.nanoTime() < threadCheckDeadline);
        }
      }
    }

    Instant completedAt = Instant.now();
    Path reportPath = runDirectory.resolve("run-metadata.json");
    String report = createReport(
      runId, status, startedAt, completedAt, contextStartupNanos, beanResolutionNanos,
      smokeRenderNanos, shutdownNanos, smokeOutputLength, remainingRendererWorkerThreads,
      rendererCapacity, executionTimeoutMillis, compilerCacheCapacity, compilationCountBefore,
      compilationCountAfter, cacheHitCountBefore, cacheHitCountAfter,
      failureType, failureMessage);
    Files.writeString(reportPath, report, StandardCharsets.UTF_8,
      StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    return new RunResult(runId, status, reportPath);
  }

  private static String createReport(
    String runId,
    String status,
    Instant startedAt,
    Instant completedAt,
    long contextStartupNanos,
    long beanResolutionNanos,
    long smokeRenderNanos,
    long shutdownNanos,
    int smokeOutputLength,
    int remainingRendererWorkerThreads,
    int rendererCapacity,
    long executionTimeoutMillis,
    int compilerCacheCapacity,
    long compilationCountBefore,
    long compilationCountAfter,
    long cacheHitCountBefore,
    long cacheHitCountAfter,
    String failureType,
    String failureMessage) {
    Runtime runtime = Runtime.getRuntime();
    var memory = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
    return "{\n"
      + "  \"schemaVersion\": \"1.0\",\n"
      + "  \"workItem\": \"JEXL-007.4.3.1\",\n"
      + "  \"runId\": " + quote(runId) + ",\n"
      + "  \"status\": " + quote(status) + ",\n"
      + "  \"startedAt\": " + quote(startedAt.toString()) + ",\n"
      + "  \"completedAt\": " + quote(completedAt.toString()) + ",\n"
      + "  \"measurements\": {\n"
      + "    \"springContextStartupNanos\": " + numberOrNull(contextStartupNanos) + ",\n"
      + "    \"requiredBeanResolutionNanos\": " + numberOrNull(beanResolutionNanos) + ",\n"
      + "    \"smokeRenderNanos\": " + numberOrNull(smokeRenderNanos) + ",\n"
      + "    \"springContextShutdownNanos\": " + numberOrNull(shutdownNanos) + ",\n"
      + "    \"smokeOutputLengthCharacters\": " + numberOrNull(smokeOutputLength) + ",\n"
      + "    \"remainingRendererWorkerThreadsAfterShutdown\": " + numberOrNull(remainingRendererWorkerThreads) + "\n"
      + "  },\n"
      + "  \"effectiveConfiguration\": {\n"
      + "    \"maxConcurrentEvaluations\": " + numberOrNull(rendererCapacity) + ",\n"
      + "    \"executionTimeoutMillis\": " + numberOrNull(executionTimeoutMillis) + ",\n"
      + "    \"compilerCacheCapacity\": " + numberOrNull(compilerCacheCapacity) + "\n"
      + "  },\n"
      + "  \"compilerCounters\": {\n"
      + "    \"compilationCountBefore\": " + numberOrNull(compilationCountBefore) + ",\n"
      + "    \"compilationCountAfter\": " + numberOrNull(compilationCountAfter) + ",\n"
      + "    \"cacheHitCountBefore\": " + numberOrNull(cacheHitCountBefore) + ",\n"
      + "    \"cacheHitCountAfter\": " + numberOrNull(cacheHitCountAfter) + "\n"
      + "  },\n"
      + "  \"environment\": {\n"
      + "    \"javaVersion\": " + quote(System.getProperty("java.version")) + ",\n"
      + "    \"javaVendor\": " + quote(System.getProperty("java.vendor")) + ",\n"
      + "    \"vmName\": " + quote(System.getProperty("java.vm.name")) + ",\n"
      + "    \"osName\": " + quote(System.getProperty("os.name")) + ",\n"
      + "    \"osVersion\": " + quote(System.getProperty("os.version")) + ",\n"
      + "    \"osArchitecture\": " + quote(System.getProperty("os.arch")) + ",\n"
      + "    \"availableProcessors\": " + runtime.availableProcessors() + ",\n"
      + "    \"maxHeapBytes\": " + runtime.maxMemory() + ",\n"
      + "    \"heapUsedBytesAtReport\": " + memory.getUsed() + ",\n"
      + "    \"inputArguments\": " + stringArray(ManagementFactory.getRuntimeMXBean().getInputArguments()) + "\n"
      + "  },\n"
      + "  \"failure\": {\n"
      + "    \"type\": " + quoteOrNull(failureType) + ",\n"
      + "    \"message\": " + quoteOrNull(failureMessage) + "\n"
      + "  },\n"
      + "  \"notes\": [\n"
      + "    \"Foundation readiness run only; no load workload was executed.\",\n"
      + "    \"Renderer lifecycle was closed through Spring application-context shutdown.\",\n"
      + "    \"Smoke render timing is a readiness observation, not a performance benchmark.\"\n"
      + "  ]\n"
      + "}\n";
  }

  private static int countRendererWorkerThreads() {
    return (int) Thread.getAllStackTraces().keySet().stream()
      .filter(Thread::isAlive)
      .filter(thread -> thread.getName().startsWith("jexl-evaluation-"))
      .count();
  }

  private static void requireSame(Object first, Object second, String message) {
    if (first != second) {
      throw new IllegalStateException(message);
    }
  }

  private static String numberOrNull(long value) {
    return value < 0 ? "null" : Long.toString(value);
  }

  private static String numberOrNull(int value) {
    return value < 0 ? "null" : Integer.toString(value);
  }

  private static String quoteOrNull(String value) {
    return value == null ? "null" : quote(value);
  }

  private static String quote(String value) {
    if (value == null) return "null";
    StringBuilder result = new StringBuilder(value.length() + 2).append('"');
    for (int i = 0; i < value.length(); i++) {
      char character = value.charAt(i);
      switch (character) {
        case '"' -> result.append("\\\"");
        case '\\' -> result.append("\\\\");
        case '\b' -> result.append("\\b");
        case '\f' -> result.append("\\f");
        case '\n' -> result.append("\\n");
        case '\r' -> result.append("\\r");
        case '\t' -> result.append("\\t");
        default -> {
          if (character < 0x20) result.append(String.format("\\u%04x", (int) character));
          else result.append(character);
        }
      }
    }
    return result.append('"').toString();
  }

  private static String stringArray(java.util.List<String> values) {
    return values.stream().map(IntegrationHarnessFoundation::quote)
      .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
  }

  record RunResult(String runId, String status, Path reportPath) { }
}
