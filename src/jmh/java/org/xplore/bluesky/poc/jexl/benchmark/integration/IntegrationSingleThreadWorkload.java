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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.apache.commons.jexl3.JexlEngine;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.jexl.spring.JexlResourceProperties;
import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

/** Executes deterministic, sequential rendering workloads against the real Spring beans. */
public final class IntegrationSingleThreadWorkload {
  private static final DateTimeFormatter RUN_STAMP =
    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

  private IntegrationSingleThreadWorkload() { }

  public static void main(String[] args) throws Exception {
    int warmupIterations = integerProperty("jexl.integration.warmupIterations", 1_000);
    int measurementIterations = integerProperty("jexl.integration.measurementIterations", 10_000);
    RunResult result = execute(
      Path.of("benchmark-results", "integration-load", "runs"),
      warmupIterations,
      measurementIterations);

    System.out.println("Single-thread workload status: " + result.status());
    System.out.println("Warm-up iterations/workload: " + warmupIterations);
    System.out.println("Measurement iterations/workload: " + measurementIterations);
    System.out.println("Run ID: " + result.runId());
    System.out.println("Report: " + result.reportPath());
    if (!"SUCCESS".equals(result.status())) {
      throw new IllegalStateException(
        "Single-thread workload failed; inspect " + result.reportPath());
    }
  }

  static RunResult execute(Path reportRoot, int warmupIterations, int measurementIterations)
    throws IOException {
    if (warmupIterations < 0 || measurementIterations <= 0) {
      throw new IllegalArgumentException(
        "warmupIterations must be non-negative and measurementIterations must be positive");
    }

    String runId = RUN_STAMP.format(Instant.now()) + "-" + UUID.randomUUID().toString().substring(0, 8);
    Files.createDirectories(reportRoot);
    Path runDirectory = reportRoot.resolve(runId);
    Files.createDirectory(runDirectory);

    Instant startedAt = Instant.now();
    long contextStartNanos = System.nanoTime();
    long contextStartupNanos = -1L;
    long beanResolutionNanos = -1L;
    long shutdownNanos = -1L;
    int remainingRendererWorkerThreads = -1;
    int rendererCapacity = -1;
    long executionTimeoutMillis = -1L;
    int compilerCacheCapacity = -1;
    String status = "FAILED";
    String failureType = null;
    String failureMessage = null;
    List<WorkloadResult> results = new ArrayList<>();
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
      if (properties == null || engine == null) {
        throw new IllegalStateException("Required Spring infrastructure bean is missing");
      }
      requireSame(context.getBean(ResourceControlConfig.class), resourceConfig,
        "ResourceControlConfig must be a Spring singleton");
      requireSame(context.getBean(ExpressionCompiler.class), compiler,
        "ExpressionCompiler must be a Spring singleton");
      requireSame(context.getBean(ExpressionTemplateRenderer.class), renderer,
        "ExpressionTemplateRenderer must be a Spring singleton");
      rendererCapacity = resourceConfig.maxConcurrentEvaluations();
      executionTimeoutMillis = resourceConfig.executionTimeout().toMillis();
      compilerCacheCapacity = compiler.cacheCapacity();
      beanResolutionNanos = System.nanoTime() - beanStartNanos;

      List<Workload> workloads = workloads(resourceConfig);
      for (Workload workload : workloads) {
        results.add(executeWorkload(
          renderer, compiler, workload, warmupIterations, measurementIterations));
      }
      status = results.stream().allMatch(result -> result.failedRequests() == 0)
        ? "SUCCESS" : "FAILED";
    } catch (Exception failure) {
      failureType = failure.getClass().getName();
      failureMessage = failure.getMessage();
    } finally {
      if (context != null) {
        long shutdownStartNanos = System.nanoTime();
        try {
          context.close();
        } catch (Exception shutdownFailure) {
          status = "FAILED";
          if (failureType == null) {
            failureType = shutdownFailure.getClass().getName();
            failureMessage = shutdownFailure.getMessage();
          }
        } finally {
          shutdownNanos = System.nanoTime() - shutdownStartNanos;
          long deadline = System.nanoTime() + 2_000_000_000L;
          do {
            remainingRendererWorkerThreads = countRendererWorkerThreads();
            if (remainingRendererWorkerThreads == 0) break;
            try {
              Thread.sleep(10L);
            } catch (InterruptedException interrupted) {
              Thread.currentThread().interrupt();
              break;
            }
          } while (System.nanoTime() < deadline);
          if (remainingRendererWorkerThreads > 0) status = "FAILED";
        }
      }
    }

    Instant completedAt = Instant.now();
    Path reportPath = runDirectory.resolve("workload-results.json");
    Files.writeString(reportPath, createReport(
      runId, status, startedAt, completedAt, warmupIterations, measurementIterations,
      contextStartupNanos, beanResolutionNanos, shutdownNanos,
      remainingRendererWorkerThreads, rendererCapacity, executionTimeoutMillis,
      compilerCacheCapacity, results, failureType, failureMessage),
      StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    Files.writeString(runDirectory.resolve("summary.md"), createSummary(
      runId, status, warmupIterations, measurementIterations, results),
      StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    IntegrationReportSupport.writeArtifacts(runDirectory, reportPath);
    return new RunResult(runId, status, reportPath);
  }

  private static WorkloadResult executeWorkload(
    ExpressionTemplateRenderer renderer,
    ExpressionCompiler compiler,
    Workload workload,
    int warmupIterations,
    int measurementIterations) {
    for (int i = 0; i < warmupIterations; i++) {
      if (workload.clearCacheBeforeEachRequest()) compiler.clearCache();
      String output = render(renderer, workload, workload.contextFactory().get());
      requireExpectedOutput(workload, output);
    }

    long compilationBefore = compiler.compilationCount();
    long cacheHitsBefore = compiler.cacheHitCount();
    long cacheSizeBefore = compiler.cacheSize();
    List<Long> latencySamples = new ArrayList<>(measurementIterations);
    long failedRequests = 0;
    String firstFailure = null;
    long measurementStart = System.nanoTime();

    for (int i = 0; i < measurementIterations; i++) {
      if (workload.clearCacheBeforeEachRequest()) compiler.clearCache();
      try {
        RenderingContext renderingContext = workload.contextFactory().get();
        long requestStart = System.nanoTime();
        String output = render(renderer, workload, renderingContext);
        long latency = System.nanoTime() - requestStart;
        requireExpectedOutput(workload, output);
        latencySamples.add(latency);
      } catch (RuntimeException failure) {
        failedRequests++;
        if (firstFailure == null) firstFailure = failure.getClass().getName() + ": " + failure.getMessage();
      }
    }

    long measurementElapsed = System.nanoTime() - measurementStart;
    return new WorkloadResult(
      workload.id(), workload.outputFormat(), workload.cacheMode(),
      measurementIterations, latencySamples.size(), failedRequests,
      measurementElapsed, latencySamples,
      compilationBefore, compiler.compilationCount(),
      cacheHitsBefore, compiler.cacheHitCount(),
      cacheSizeBefore, compiler.cacheSize(), firstFailure);
  }

  private static String render(
    ExpressionTemplateRenderer renderer, Workload workload, RenderingContext context) {
    return "HTML".equals(workload.outputFormat())
      ? renderer.renderHtml(workload.template(), context)
      : renderer.renderPlainText(workload.template(), context);
  }

  private static void requireExpectedOutput(Workload workload, String output) {
    if (!workload.expectedOutput().equals(output)) {
      throw new IllegalStateException(
        "Unexpected output for " + workload.id() + "; expected length="
          + workload.expectedOutput().length() + ", actual length="
          + (output == null ? -1 : output.length()));
    }
  }

  private static List<Workload> workloads(ResourceControlConfig config) {
    return List.of(
      new Workload("TXT-01-STATIC", "TEXT", "WARM", false,
        "JEXL single-thread static template", "JEXL single-thread static template",
        () -> new RenderingContext(Map.of(), config)),
      new Workload("TXT-02-INTERPOLATION-WARM", "TEXT", "WARM", false,
        "Hello ${message}", "Hello single-thread",
        () -> new RenderingContext(Map.of("message", "single-thread"), config)),
      new Workload("TXT-03-INTERPOLATION-COLD", "TEXT", "COLD_PER_REQUEST", true,
        "Value=${value + 1}", "Value=42",
        () -> new RenderingContext(Map.of("value", 41), config)),
      new Workload("TXT-04-CONDITIONAL", "TEXT", "WARM", false,
        "$$if (enabled)\nactive\n$$else\ninactive\n$$endif\n", "active\n",
        () -> new RenderingContext(Map.of("enabled", true), config)),
      new Workload("TXT-05-ITERATION", "TEXT", "WARM", false,
        "$$for (var item : items)\n${item}\n$$endfor\n", "alpha\nbeta\ngamma\n",
        () -> new RenderingContext(Map.of("items", List.of("alpha", "beta", "gamma")), config)),
      new Workload("HTML-01-INTERPOLATION", "HTML", "WARM", false,
        "<p>Hello ${name}</p>", "<p>Hello JEXL</p>",
        () -> new RenderingContext(Map.of("name", "JEXL"), config)));
  }

  private static String createReport(
    String runId, String status, Instant startedAt, Instant completedAt,
    int warmupIterations, int measurementIterations,
    long contextStartupNanos, long beanResolutionNanos, long shutdownNanos,
    int remainingRendererWorkerThreads, int rendererCapacity,
    long executionTimeoutMillis, int compilerCacheCapacity,
    List<WorkloadResult> results, String failureType, String failureMessage) {
    Runtime runtime = Runtime.getRuntime();
    var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
    StringBuilder json = new StringBuilder();
    json.append("{\n")
      .append("  \"schemaVersion\": \"1.1\",\n")
      .append("  \"workItem\": \"JEXL-007.4.3.2\",\n")
      .append("  \"reportingWorkItem\": \"JEXL-007.4.3.4\",\n")
      .append("  \"runId\": ").append(quote(runId)).append(",\n")
      .append("  \"status\": ").append(quote(status)).append(",\n")
      .append("  \"startedAt\": ").append(quote(startedAt.toString())).append(",\n")
      .append("  \"completedAt\": ").append(quote(completedAt.toString())).append(",\n")
      .append("  \"workloadParameters\": {\n")
      .append("    \"mode\": \"SINGLE_THREAD_SEQUENTIAL\",\n")
      .append("    \"warmupIterationsPerWorkload\": ").append(warmupIterations).append(",\n")
      .append("    \"measurementIterationsPerWorkload\": ").append(measurementIterations).append("\n")
      .append("  },\n")
      .append("  \"effectiveConfiguration\": {\n")
      .append("    \"maxConcurrentEvaluations\": ").append(numberOrNull(rendererCapacity)).append(",\n")
      .append("    \"executionTimeoutMillis\": ").append(numberOrNull(executionTimeoutMillis)).append(",\n")
      .append("    \"compilerCacheCapacity\": ").append(numberOrNull(compilerCacheCapacity)).append("\n")
      .append("  },\n")
      .append("  \"lifecycle\": {\n")
      .append("    \"springContextStartupNanos\": ").append(numberOrNull(contextStartupNanos)).append(",\n")
      .append("    \"requiredBeanResolutionNanos\": ").append(numberOrNull(beanResolutionNanos)).append(",\n")
      .append("    \"springContextShutdownNanos\": ").append(numberOrNull(shutdownNanos)).append(",\n")
      .append("    \"remainingRendererWorkerThreadsAfterShutdown\": ").append(numberOrNull(remainingRendererWorkerThreads)).append("\n")
      .append("  },\n")
      .append("  \"environment\": {\n")
      .append("    \"javaVersion\": ").append(quote(System.getProperty("java.version"))).append(",\n")
      .append("    \"javaVendor\": ").append(quote(System.getProperty("java.vendor"))).append(",\n")
      .append("    \"vmName\": ").append(quote(System.getProperty("java.vm.name"))).append(",\n")
      .append("    \"osName\": ").append(quote(System.getProperty("os.name"))).append(",\n")
      .append("    \"osVersion\": ").append(quote(System.getProperty("os.version"))).append(",\n")
      .append("    \"osArchitecture\": ").append(quote(System.getProperty("os.arch"))).append(",\n")
      .append("    \"availableProcessors\": ").append(runtime.availableProcessors()).append(",\n")
      .append("    \"maxHeapBytes\": ").append(runtime.maxMemory()).append(",\n")
      .append("    \"heapUsedBytesAtReport\": ").append(heap.getUsed()).append(",\n")
      .append("    \"inputArguments\": ").append(stringArray(ManagementFactory.getRuntimeMXBean().getInputArguments())).append("\n")
      .append("  },\n")
      .append("  \"workloads\": [\n");

    for (int i = 0; i < results.size(); i++) {
      appendWorkloadJson(json, results.get(i));
      if (i + 1 < results.size()) json.append(",");
      json.append("\n");
    }
    json.append("  ],\n")
      .append("  \"failure\": {\n")
      .append("    \"type\": ").append(quoteOrNull(failureType)).append(",\n")
      .append("    \"message\": ").append(quoteOrNull(failureMessage)).append("\n")
      .append("  },\n")
      .append("  \"notes\": [\n")
      .append("    \"All measured renderer invocations were submitted sequentially by one caller thread.\",\n")
      .append("    \"Request latency excludes RenderingContext construction, output comparison, and report writing.\",\n")
      .append("    \"Cold-cache mode clears the existing compiler cache before each measured invocation, outside request latency; loop throughput includes this preparation cost.\",\n")
      .append("    \"No concurrent workload or performance acceptance threshold was applied.\"\n")
      .append("  ]\n")
      .append("}\n");
    return json.toString();
  }

  private static void appendWorkloadJson(StringBuilder json, WorkloadResult result) {
    json.append("    {\n")
      .append("      \"workloadId\": ").append(quote(result.workloadId())).append(",\n")
      .append("      \"outputFormat\": ").append(quote(result.outputFormat())).append(",\n")
      .append("      \"cacheMode\": ").append(quote(result.cacheMode())).append(",\n")
      .append("      \"requestCounts\": {\n")
      .append("        \"offered\": ").append(result.offeredRequests()).append(",\n")
      .append("        \"successful\": ").append(result.successfulRequests()).append(",\n")
      .append("        \"failed\": ").append(result.failedRequests()).append("\n")
      .append("      },\n")
      .append("      \"measurementElapsedNanos\": ").append(result.measurementElapsedNanos()).append(",\n")
      .append("      \"successfulThroughputPerSecond\": ").append(decimal(result.successfulThroughputPerSecond())).append(",\n")
      .append("      \"latencyNanos\": {\n")
      .append("        \"min\": ").append(numberOrNull(result.minimumLatencyNanos())).append(",\n")
      .append("        \"mean\": ").append(decimal(result.meanLatencyNanos())).append(",\n")
      .append("        \"p50\": ").append(numberOrNull(result.percentile(0.50))).append(",\n")
      .append("        \"p95\": ").append(numberOrNull(result.percentile(0.95))).append(",\n")
      .append("        \"p99\": ").append(numberOrNull(result.percentile(0.99))).append(",\n")
      .append("        \"max\": ").append(numberOrNull(result.maximumLatencyNanos())).append("\n")
      .append("      },\n")
      .append("      \"compilerCounters\": {\n")
      .append("        \"compilationCountBefore\": ").append(result.compilationCountBefore()).append(",\n")
      .append("        \"compilationCountAfter\": ").append(result.compilationCountAfter()).append(",\n")
      .append("        \"compilationCountDelta\": ").append(result.compilationCountAfter() - result.compilationCountBefore()).append(",\n")
      .append("        \"cacheHitCountBefore\": ").append(result.cacheHitsBefore()).append(",\n")
      .append("        \"cacheHitCountAfter\": ").append(result.cacheHitsAfter()).append(",\n")
      .append("        \"cacheHitCountDelta\": ").append(result.cacheHitsAfter() - result.cacheHitsBefore()).append(",\n")
      .append("        \"cacheSizeBefore\": ").append(result.cacheSizeBefore()).append(",\n")
      .append("        \"cacheSizeAfter\": ").append(result.cacheSizeAfter()).append("\n")
      .append("      },\n")
      .append("      \"firstFailure\": ").append(quoteOrNull(result.firstFailure())).append("\n")
      .append("    }");
  }

  private static String createSummary(
    String runId, String status, int warmupIterations, int measurementIterations,
    List<WorkloadResult> results) {
    StringBuilder summary = new StringBuilder("# JEXL-007.4.3.2 — Single-thread Workload\n\n")
      .append("- **Run ID:** ").append(runId).append("\n")
      .append("- **Status:** ").append(status).append("\n")
      .append("- **Mode:** Single-thread sequential\n")
      .append("- **Warm-up iterations/workload:** ").append(warmupIterations).append("\n")
      .append("- **Measurement iterations/workload:** ").append(measurementIterations).append("\n\n")
      .append("| Workload | Format | Cache mode | Success | Failed | Mean latency (µs) | p95 (µs) | Throughput (/s) |\n")
      .append("|---|---|---|---:|---:|---:|---:|---:|\n");
    for (WorkloadResult result : results) {
      summary.append('|').append(result.workloadId()).append('|')
        .append(result.outputFormat()).append('|').append(result.cacheMode()).append('|')
        .append(result.successfulRequests()).append('|').append(result.failedRequests()).append('|')
        .append(result.latencySamples().isEmpty() ? "n/a" : decimal(result.meanLatencyNanos() / 1_000.0)).append('|')
        .append(result.latencySamples().isEmpty() ? "n/a" : decimal(result.percentile(0.95) / 1_000.0)).append('|')
        .append(decimal(result.successfulThroughputPerSecond())).append("|\n");
    }
    return summary.append("\nRequest latency excludes context creation. Cold-cache throughput includes the per-request cache-clear preparation in the measured-loop elapsed time. See `workload-results.json` for raw nanosecond measurements and compiler/cache counters.\n").toString();
  }

  private static int integerProperty(String name, int defaultValue) {
    String value = System.getProperty(name);
    if (value == null || value.isBlank()) return defaultValue;
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException exception) {
      throw new IllegalArgumentException(name + " must be an integer", exception);
    }
  }

  private static int countRendererWorkerThreads() {
    return (int) Thread.getAllStackTraces().keySet().stream()
      .filter(Thread::isAlive)
      .filter(thread -> thread.getName().startsWith("jexl-evaluation-"))
      .count();
  }

  private static void requireSame(Object first, Object second, String message) {
    if (first != second) throw new IllegalStateException(message);
  }

  private static String numberOrNull(long value) {
    return value < 0 ? "null" : Long.toString(value);
  }

  private static String numberOrNull(int value) {
    return value < 0 ? "null" : Integer.toString(value);
  }

  private static String decimal(double value) {
    return Double.isFinite(value) ? String.format(java.util.Locale.ROOT, "%.3f", value) : "null";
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

  private static String stringArray(List<String> values) {
    return values.stream().map(IntegrationSingleThreadWorkload::quote)
      .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
  }

  private record Workload(
    String id, String outputFormat, String cacheMode, boolean clearCacheBeforeEachRequest,
    String template, String expectedOutput, Supplier<RenderingContext> contextFactory) { }

  private record WorkloadResult(
    String workloadId, String outputFormat, String cacheMode,
    long offeredRequests, long successfulRequests, long failedRequests,
    long measurementElapsedNanos, List<Long> latencySamples,
    long compilationCountBefore, long compilationCountAfter,
    long cacheHitsBefore, long cacheHitsAfter,
    long cacheSizeBefore, long cacheSizeAfter, String firstFailure) {
    private WorkloadResult {
      latencySamples = latencySamples.stream().sorted(Comparator.naturalOrder()).toList();
    }

    long minimumLatencyNanos() {
      return latencySamples.isEmpty() ? -1L : latencySamples.get(0);
    }

    long maximumLatencyNanos() {
      return latencySamples.isEmpty() ? -1L : latencySamples.get(latencySamples.size() - 1);
    }

    double meanLatencyNanos() {
      return latencySamples.isEmpty()
        ? Double.NaN
        : latencySamples.stream().mapToLong(Long::longValue).average().orElse(Double.NaN);
    }

    long percentile(double percentile) {
      if (latencySamples.isEmpty()) return -1L;
      int index = (int) Math.ceil(percentile * latencySamples.size()) - 1;
      return latencySamples.get(Math.max(0, Math.min(index, latencySamples.size() - 1)));
    }

    double successfulThroughputPerSecond() {
      return measurementElapsedNanos <= 0 ? Double.NaN
        : successfulRequests * 1_000_000_000.0 / measurementElapsedNanos;
    }
  }

  record RunResult(String runId, String status, Path reportPath) { }
}
