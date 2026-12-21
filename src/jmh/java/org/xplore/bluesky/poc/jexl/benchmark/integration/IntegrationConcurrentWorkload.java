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
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import org.apache.commons.jexl3.JexlEngine;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.MapPropertySource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;
import org.xplore.bluesky.poc.notification.rendering.ExpressionCompiler;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

/** Executes coordinated concurrent rendering workloads against Spring-managed renderer beans. */
public final class IntegrationConcurrentWorkload {
  private static final DateTimeFormatter RUN_STAMP =
    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
  private static final Path DEFAULT_REPORT_ROOT =
    Path.of("benchmark-results", "integration-load", "runs");
  private static final String CALLER_THREAD_PREFIX = "jexl-benchmark-caller-";

  private IntegrationConcurrentWorkload() { }

  public static void main(String[] args) throws Exception {
    List<Integer> concurrencyLevels = integerListProperty(
      "jexl.integration.concurrencyLevels", List.of(1, 2, 4, 8));
    int warmupIterations = integerProperty("jexl.integration.warmupIterations", 100);
    int measurementIterations = integerProperty("jexl.integration.measurementIterations", 1_000);
    int startTimeoutSeconds = integerProperty("jexl.integration.startTimeoutSeconds", 30);
    int completionTimeoutSeconds = integerProperty("jexl.integration.completionTimeoutSeconds", 120);

    RunResult result = execute(DEFAULT_REPORT_ROOT, concurrencyLevels, warmupIterations,
      measurementIterations, startTimeoutSeconds, completionTimeoutSeconds);
    System.out.println("Concurrent workload status: " + result.status());
    System.out.println("Run ID: " + result.runId());
    System.out.println("Report: " + result.reportPath());
    if (!"SUCCESS".equals(result.status())) {
      throw new IllegalStateException("Concurrent workload failed; inspect " + result.reportPath());
    }
  }

  static RunResult execute(Path reportRoot, List<Integer> concurrencyLevels,
      int warmupIterations, int measurementIterations, int startTimeoutSeconds,
      int completionTimeoutSeconds) throws IOException {
    validateArguments(concurrencyLevels, warmupIterations, measurementIterations,
      startTimeoutSeconds, completionTimeoutSeconds);

    String runId = RUN_STAMP.format(Instant.now()) + "-" + UUID.randomUUID().toString().substring(0, 8);
    Files.createDirectories(reportRoot);
    Path runDirectory = reportRoot.resolve(runId);
    Files.createDirectory(runDirectory);

    Instant startedAt = Instant.now();
    List<ConcurrencyResult> concurrencyResults = new ArrayList<>();
    String status = "SUCCESS";
    String failureType = null;
    String failureMessage = null;

    for (int concurrency : concurrencyLevels) {
      try {
        ConcurrencyResult result = executeConcurrencyLevel(
          concurrency, warmupIterations, measurementIterations,
          startTimeoutSeconds, completionTimeoutSeconds);
        concurrencyResults.add(result);
        if (result.failedRequests() > 0 || result.remainingRendererWorkerThreads() > 0
            || result.remainingCallerThreads() > 0) {
          status = "FAILED";
          if (result.failedRequests() > 0 && failureType == null) {
            failureType = "BENCHMARK_REQUEST_FAILURE";
            failureMessage = result.workloads().stream()
              .map(WorkloadResult::firstFailure)
              .filter(Objects::nonNull)
              .findFirst()
              .orElse("One or more benchmark requests failed; inspect workload failure details");
          } else if (failureType == null) {
            failureType = "BENCHMARK_THREAD_CLEANUP_FAILURE";
            failureMessage = "Benchmark worker thread cleanup did not complete; inspect lifecycle counts";
          }
        }
      } catch (Exception failure) {
        status = "FAILED";
        failureType = failure.getClass().getName();
        failureMessage = failure.getMessage();
        break;
      }
    }

    Instant completedAt = Instant.now();
    Path reportPath = runDirectory.resolve("workload-results.json");
    Files.writeString(reportPath, createReport(runId, status, startedAt, completedAt,
      concurrencyLevels, warmupIterations, measurementIterations, startTimeoutSeconds,
      completionTimeoutSeconds, concurrencyResults, failureType, failureMessage),
      StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    Files.writeString(runDirectory.resolve("summary.md"), createSummary(runId, status,
      concurrencyLevels, warmupIterations, measurementIterations, concurrencyResults),
      StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    IntegrationReportSupport.writeArtifacts(runDirectory, reportPath);
    return new RunResult(runId, status, reportPath);
  }

  private static ConcurrencyResult executeConcurrencyLevel(int concurrency,
      int warmupIterations, int measurementIterations, int startTimeoutSeconds,
      int completionTimeoutSeconds) throws Exception {
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
      "jexlConcurrentWorkload", Map.of("jexl.integration.renderer-capacity", concurrency)));
    long contextStart = System.nanoTime();
    long startupNanos = -1L;
    long beanResolutionNanos = -1L;
    long shutdownNanos = -1L;
    int remainingRendererThreads = -1;
    int remainingCallerThreads = -1;
    List<WorkloadResult> workloadResults = new ArrayList<>();
    long offered = 0;
    long failed = 0;
    int configuredCapacity = -1;
    int sourceConfiguredCapacity = -1;
    long timeoutMillis = -1L;
    int cacheCapacity = -1;

    try {
      context.register(ConcurrentBenchmarkSpringConfiguration.class);
      context.refresh();
      startupNanos = System.nanoTime() - contextStart;

      long beanStart = System.nanoTime();
      ResourceControlConfig resourceConfig =
        context.getBean("concurrentBenchmarkResourceControlConfig", ResourceControlConfig.class);
      ResourceControlConfig sourceConfig =
        context.getBean("resourceControlConfig", ResourceControlConfig.class);
      JexlEngine engine = context.getBean(JexlEngine.class);
      ExpressionCompiler compiler = context.getBean(ExpressionCompiler.class);
      ExpressionTemplateRenderer renderer = context.getBean(ExpressionTemplateRenderer.class);
      requireSame(context.getBean(ExpressionCompiler.class), compiler,
        "ExpressionCompiler must be a Spring singleton");
      requireSame(context.getBean(ExpressionTemplateRenderer.class), renderer,
        "ExpressionTemplateRenderer must be a Spring singleton");
      requireSame(context.getBean(ResourceControlConfig.class), resourceConfig,
        "Benchmark ResourceControlConfig must be the primary Spring bean");
      if (engine == null || resourceConfig.maxConcurrentEvaluations() != concurrency) {
        throw new IllegalStateException("Benchmark renderer capacity was not applied correctly");
      }
      configuredCapacity = resourceConfig.maxConcurrentEvaluations();
      sourceConfiguredCapacity = sourceConfig.maxConcurrentEvaluations();
      timeoutMillis = resourceConfig.executionTimeout().toMillis();
      cacheCapacity = compiler.cacheCapacity();
      beanResolutionNanos = System.nanoTime() - beanStart;

      for (Workload workload : workloads(resourceConfig)) {
        compiler.clearCache();
        WorkloadResult result = executeWorkload(renderer, compiler, workload, concurrency,
          warmupIterations, measurementIterations, startTimeoutSeconds, completionTimeoutSeconds);
        workloadResults.add(result);
        offered += result.offeredRequests() + result.preloadOffered()
          + result.warmupSuccessful() + result.warmupFailed();
        failed += result.failedRequests() + result.preloadFailed() + result.warmupFailed();
        remainingCallerThreads = Math.max(remainingCallerThreads, result.remainingCallerThreads());
      }
      remainingRendererThreads = 0;
    } finally {
      long shutdownStart = System.nanoTime();
      try {
        context.close();
      } finally {
        shutdownNanos = System.nanoTime() - shutdownStart;
        remainingRendererThreads = awaitNoThreads("jexl-evaluation-", 2_000L);
        int callerThreadsAfter = awaitNoThreads(CALLER_THREAD_PREFIX, 2_000L);
        remainingCallerThreads = Math.max(remainingCallerThreads, callerThreadsAfter);
      }
    }

    ConcurrencyResult result = new ConcurrencyResult(concurrency, offered, offered - failed, failed,
      startupNanos, beanResolutionNanos, shutdownNanos, configuredCapacity,
      sourceConfiguredCapacity, timeoutMillis, cacheCapacity, remainingRendererThreads,
      remainingCallerThreads, workloadResults);
    validateResultAccounting(result);
    return result;
  }

  private static WorkloadResult executeWorkload(ExpressionTemplateRenderer renderer,
      ExpressionCompiler compiler, Workload workload, int concurrency,
      int warmupIterations, int measurementIterations, int startTimeoutSeconds,
      int completionTimeoutSeconds) throws Exception {
    PhaseResult warmup;
    String preloadFailure = null;
    long preloadOffered = workload.cacheMode().equals("WARM") ? 1L : 0L;
    if (preloadOffered > 0) {
      Request preload = workload.requestFactory().apply(0, -1);
      try {
        requireExpectedOutput(workload, preload, render(renderer, workload, preload));
      } catch (RuntimeException failure) {
        preloadFailure = failureDetail("PRELOAD", workload, preload, failure);
      }
    }

    if (preloadFailure != null) {
      warmup = emptyPhase(preloadFailure);
    } else {
      warmup = runPhase(renderer, workload, concurrency, warmupIterations,
        false, startTimeoutSeconds, completionTimeoutSeconds);
    }

    long compilationBefore = compiler.compilationCount();
    long cacheHitsBefore = compiler.cacheHitCount();
    long cacheSizeBefore = compiler.cacheSize();
    boolean measurementSkipped = preloadFailure != null || warmup.failedRequests() > 0;
    PhaseResult measurement = measurementSkipped
      ? emptyPhase(null)
      : runPhase(renderer, workload, concurrency, measurementIterations,
        true, startTimeoutSeconds, completionTimeoutSeconds);
    String firstFailure = preloadFailure != null ? preloadFailure
      : warmup.firstFailure() != null ? warmup.firstFailure() : measurement.firstFailure();
    long warmupFailed = warmup.failedRequests();

    return new WorkloadResult(workload.id(), workload.outputFormat(), workload.cacheMode(),
      measurementSkipped ? 0L : (long) concurrency * measurementIterations,
      measurement.successfulRequests(), measurement.failedRequests(), measurement.elapsedNanos(),
      measurement.latencySamples(), compilationBefore, compiler.compilationCount(),
      cacheHitsBefore, compiler.cacheHitCount(), cacheSizeBefore, compiler.cacheSize(), firstFailure,
      preloadOffered, preloadFailure == null ? 0L : 1L,
      warmup.successfulRequests(), warmupFailed, measurementSkipped,
      java.util.stream.Stream.concat(warmup.failureDetails().stream(), measurement.failureDetails().stream()).toList(),
      Math.max(warmup.remainingCallerThreads(), measurement.remainingCallerThreads()));
  }

  private static PhaseResult runPhase(ExpressionTemplateRenderer renderer, Workload workload,
      int concurrency, int iterationsPerWorker, boolean measured, int startTimeoutSeconds,
      int completionTimeoutSeconds) throws Exception {
    if (iterationsPerWorker == 0) {
      return new PhaseResult(0, 0, 0, List.of(), null, List.of(), 0);
    }

    AtomicInteger threadSequence = new AtomicInteger();
    ThreadFactory threadFactory = task -> new Thread(task,
      CALLER_THREAD_PREFIX + threadSequence.incrementAndGet());
    ThreadPoolExecutor executor = new ThreadPoolExecutor(concurrency, concurrency, 0L,
      TimeUnit.MILLISECONDS, new java.util.concurrent.ArrayBlockingQueue<>(concurrency), threadFactory);
    executor.prestartAllCoreThreads();
    CountDownLatch ready = new CountDownLatch(concurrency);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<WorkerResult>> futures = new ArrayList<>(concurrency);
    long elapsedNanos = 0L;
    long successful = 0L;
    long failed = 0L;
    List<Long> samples = new ArrayList<>(concurrency * iterationsPerWorker);
    List<String> failureDetails = new ArrayList<>();
    String firstFailure = null;
    int remainingCallerThreads;

    try {
      for (int worker = 0; worker < concurrency; worker++) {
        final int workerIndex = worker;
        futures.add(executor.submit(() -> {
          ready.countDown();
          if (!start.await(startTimeoutSeconds, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Worker start barrier timed out");
          }
          List<Long> workerSamples = new ArrayList<>(measured ? iterationsPerWorker : 0);
          long workerSuccess = 0L;
          long workerFailure = 0L;
          String workerFirstFailure = null;
          List<String> workerFailureDetails = new ArrayList<>();
          for (int iteration = 0; iteration < iterationsPerWorker; iteration++) {
            int requestIteration = iteration + (measured ? 5_000_000 : 0);
            Request request = workload.requestFactory().apply(workerIndex, requestIteration);
            try {
              long requestStart = System.nanoTime();
              String output = render(renderer, workload, request);
              long latency = System.nanoTime() - requestStart;
              requireExpectedOutput(workload, request, output);
              workerSuccess++;
              if (measured) workerSamples.add(latency);
            } catch (RuntimeException failure) {
              workerFailure++;
              String detail = failureDetail(measured ? "MEASUREMENT" : "WARMUP",
                workload, request, failure);
              workerFailureDetails.add(detail);
              if (workerFirstFailure == null) workerFirstFailure = detail;
            }
          }
          return new WorkerResult(workerSuccess, workerFailure, workerSamples,
            workerFirstFailure, workerFailureDetails);
        }));
      }

      if (!ready.await(startTimeoutSeconds, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Not all worker threads reached the start barrier");
      }
      long phaseStart = System.nanoTime();
      start.countDown();
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(completionTimeoutSeconds);
      for (Future<WorkerResult> future : futures) {
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) throw new IllegalStateException("Worker completion deadline expired");
        WorkerResult workerResult = future.get(remaining, TimeUnit.NANOSECONDS);
        successful += workerResult.successfulRequests();
        failed += workerResult.failedRequests();
        samples.addAll(workerResult.latencySamples());
        if (firstFailure == null) firstFailure = workerResult.firstFailure();
        failureDetails.addAll(workerResult.failureDetails());
      }
      elapsedNanos = System.nanoTime() - phaseStart;
    } catch (ExecutionException failure) {
      Throwable cause = failure.getCause() == null ? failure : failure.getCause();
      firstFailure = cause.getClass().getName() + ": " + cause.getMessage();
      failed = (long) concurrency * iterationsPerWorker - successful;
      throw new IllegalStateException("Concurrent worker failed", cause);
    } finally {
      start.countDown();
      executor.shutdown();
      if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
        executor.shutdownNow();
        executor.awaitTermination(2, TimeUnit.SECONDS);
      }
      remainingCallerThreads = awaitNoThreads(CALLER_THREAD_PREFIX, 2_000L);
    }

    return new PhaseResult(successful, failed, elapsedNanos,
      samples.stream().sorted(Comparator.naturalOrder()).toList(), firstFailure,
      failureDetails, remainingCallerThreads);
  }

  private static void validateResultAccounting(ConcurrencyResult result) {
    long workloadOffered = 0L;
    long workloadSuccessful = 0L;
    long workloadFailed = 0L;
    for (WorkloadResult workload : result.workloads()) {
      if (workload.offeredRequests() != workload.successfulRequests() + workload.failedRequests()) {
        throw new IllegalStateException("Measurement request accounting mismatch for " + workload.workloadId());
      }
      if (workload.preloadFailed() > workload.preloadOffered()) {
        throw new IllegalStateException("Preload request accounting mismatch for " + workload.workloadId());
      }
      if (workload.measurementSkipped()
          && (workload.offeredRequests() != 0 || workload.successfulRequests() != 0
            || workload.failedRequests() != 0 || !workload.latencySamples().isEmpty())) {
        throw new IllegalStateException("Skipped measurement contains request results for " + workload.workloadId());
      }
      if ((workload.preloadFailed() > 0 || workload.warmupFailed() > 0)
          && !workload.measurementSkipped()) {
        throw new IllegalStateException("Measurement was not skipped after preload/warm-up failure for "
          + workload.workloadId());
      }
      long failures = workload.preloadFailed() + workload.warmupFailed() + workload.failedRequests();
      if (workload.failureDetails().size() != failures) {
        throw new IllegalStateException("Failure detail count mismatch for " + workload.workloadId());
      }
      workloadOffered += workload.offeredRequests() + workload.preloadOffered()
        + workload.warmupSuccessful() + workload.warmupFailed();
      workloadFailed += failures;
      workloadSuccessful += workload.offeredRequests() - workload.failedRequests()
        + workload.preloadOffered() - workload.preloadFailed() + workload.warmupSuccessful();
    }
    if (result.offeredRequests() != workloadOffered
        || result.failedRequests() != workloadFailed
        || result.successfulRequests() != workloadSuccessful
        || result.offeredRequests() != result.successfulRequests() + result.failedRequests()) {
      throw new IllegalStateException("Concurrency-level request accounting mismatch at level "
        + result.concurrency());
    }
  }

  private static PhaseResult emptyPhase(String firstFailure) {
    return new PhaseResult(0, 0, 0, List.of(), firstFailure,
      firstFailure == null ? List.of() : List.of(firstFailure), 0);
  }

  private static String failureDetail(String phase, Workload workload, Request request,
      RuntimeException failure) {
    return "phase=" + phase + ", workload=" + workload.id()
      + ", worker=" + request.workerIndex() + ", iteration=" + request.iteration()
      + ": " + failure.getClass().getName() + ": " + failure.getMessage();
  }

  private static String render(ExpressionTemplateRenderer renderer, Workload workload, Request request) {
    return "HTML".equals(workload.outputFormat())
      ? renderer.renderHtml(request.template(), request.context())
      : renderer.renderPlainText(request.template(), request.context());
  }

  private static void requireExpectedOutput(Workload workload, Request request, String output) {
    if (!request.expectedOutput().equals(output)) {
      throw new IllegalStateException("Unexpected output for " + workload.id()
        + "; worker=" + request.workerIndex() + ", iteration=" + request.iteration()
        + ", expectedLength=" + request.expectedOutput().length()
        + ", actualLength=" + (output == null ? -1 : output.length()));
    }
  }

  private static List<Workload> workloads(ResourceControlConfig config) {
    return List.of(
      new Workload("TXT-01-STATIC", "TEXT", "WARM", (worker, iteration) -> request(
        "JEXL concurrent static template", "JEXL concurrent static template", Map.of(), config, worker, iteration)),
      new Workload("TXT-02-INTERPOLATION-WARM", "TEXT", "WARM", (worker, iteration) -> {
        String message = "tenant-" + worker + "-request-" + iteration;
        return request("Hello ${message}", "Hello " + message,
          Map.of("message", message), config, worker, iteration);
      }),
      new Workload("TXT-03-INTERPOLATION-COLD", "TEXT", "COLD_UNIQUE_EXPRESSION", (worker, iteration) -> {
        int unique = worker * 10_000_000 + iteration + 1;
        return request("Value=${value + " + unique + "}", "Value=42",
          Map.of("value", 42 - unique), config, worker, iteration);
      }),
      new Workload("TXT-04-CONDITIONAL", "TEXT", "WARM", (worker, iteration) -> {
        boolean enabled = worker % 2 == 0;
        String expected = enabled ? "active\n" : "inactive\n";
        return request("$$if (enabled)\nactive\n$$else\ninactive\n$$endif\n", expected,
          Map.of("enabled", enabled), config, worker, iteration);
      }),
      new Workload("TXT-05-ITERATION", "TEXT", "WARM", (worker, iteration) -> {
        List<String> items = List.of("tenant-" + worker + "-alpha", "tenant-" + worker + "-beta",
          "tenant-" + worker + "-gamma");
        String expected = String.join("\n", items) + "\n";
        return request("$$for (var item : items)\n${item}\n$$endfor\n", expected,
          Map.of("items", items), config, worker, iteration);
      }),
      new Workload("HTML-01-INTERPOLATION", "HTML", "WARM", (worker, iteration) -> {
        String name = "JEXL-" + worker;
        return request("<p>Hello ${name}</p>", "<p>Hello " + name + "</p>",
          Map.of("name", name), config, worker, iteration);
      }));
  }

  private static Request request(String template, String expected, Map<String, Object> values,
      ResourceControlConfig config, int worker, int iteration) {
    return new Request(template, expected, new RenderingContext(values, config), worker, iteration);
  }

  private static String createReport(String runId, String status, Instant startedAt,
      Instant completedAt, List<Integer> concurrencyLevels, int warmupIterations,
      int measurementIterations, int startTimeoutSeconds, int completionTimeoutSeconds,
      List<ConcurrencyResult> results, String failureType, String failureMessage) {
    Runtime runtime = Runtime.getRuntime();
    var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
    StringBuilder json = new StringBuilder();
    json.append("{\n")
      .append("  \"schemaVersion\": \"1.1\",\n")
      .append("  \"workItem\": \"JEXL-007.4.3.3\",\n")
      .append("  \"reportingWorkItem\": \"JEXL-007.4.3.4\",\n")
      .append("  \"runId\": ").append(quote(runId)).append(",\n")
      .append("  \"status\": ").append(quote(status)).append(",\n")
      .append("  \"startedAt\": ").append(quote(startedAt.toString())).append(",\n")
      .append("  \"completedAt\": ").append(quote(completedAt.toString())).append(",\n")
      .append("  \"workloadParameters\": {\n")
      .append("    \"mode\": \"CONCURRENT_RENDERING\",\n")
      .append("    \"concurrencyLevels\": ").append(integerArray(concurrencyLevels)).append(",\n")
      .append("    \"warmupIterationsPerWorker\": ").append(warmupIterations).append(",\n")
      .append("    \"measurementIterationsPerWorker\": ").append(measurementIterations).append(",\n")
      .append("    \"startTimeoutSeconds\": ").append(startTimeoutSeconds).append(",\n")
      .append("    \"completionTimeoutSeconds\": ").append(completionTimeoutSeconds).append("\n")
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
      .append("  \"concurrencyResults\": [\n");
    for (int i = 0; i < results.size(); i++) {
      appendConcurrencyJson(json, results.get(i));
      if (i + 1 < results.size()) json.append(",");
      json.append("\n");
    }
    json.append("  ],\n")
      .append("  \"failure\": {\n")
      .append("    \"type\": ").append(quoteOrNull(failureType)).append(",\n")
      .append("    \"message\": ").append(quoteOrNull(failureMessage)).append("\n")
      .append("  },\n")
      .append("  \"notes\": [\n")
      .append("    \"Each concurrency level uses a fresh Spring context and a renderer capacity equal to the caller concurrency; only this benchmark ResourceControlConfig value is overridden.\",\n")
      .append("    \"The configured application resource-control capacity is recorded separately as sourceConfiguredMaxConcurrentEvaluations.\",\n")
      .append("    \"Request latency excludes request/context construction and output comparison. Measurement throughput includes worker scheduling, request/context construction and output comparison after the coordinated start release.\",\n")
      .append("    \"Cold-cache expressions are unique per worker and iteration; the shared cache is not cleared while workers are rendering.\",\n")
      .append("    \"Spring startup, bean resolution, shutdown and thread cleanup are reported separately from render measurements.\",\n")
      .append("    \"No saturation, rejection, timeout, or performance threshold test is performed.\"\n")
      .append("  ]\n")
      .append("}\n");
    return json.toString();
  }

  private static void appendConcurrencyJson(StringBuilder json, ConcurrencyResult result) {
    json.append("    {\n")
      .append("      \"concurrency\": ").append(result.concurrency()).append(",\n")
      .append("      \"requestCounts\": {\n")
      .append("        \"offered\": ").append(result.offeredRequests()).append(",\n")
      .append("        \"successful\": ").append(result.successfulRequests()).append(",\n")
      .append("        \"failed\": ").append(result.failedRequests()).append("\n")
      .append("      },\n")
      .append("      \"effectiveConfiguration\": {\n")
      .append("        \"rendererMaxConcurrentEvaluations\": ").append(result.rendererCapacity()).append(",\n")
      .append("        \"sourceConfiguredMaxConcurrentEvaluations\": ").append(result.sourceConfiguredCapacity()).append(",\n")
      .append("        \"executionTimeoutMillis\": ").append(result.executionTimeoutMillis()).append(",\n")
      .append("        \"compilerCacheCapacity\": ").append(result.compilerCacheCapacity()).append("\n")
      .append("      },\n")
      .append("      \"lifecycle\": {\n")
      .append("        \"springContextStartupNanos\": ").append(result.startupNanos()).append(",\n")
      .append("        \"requiredBeanResolutionNanos\": ").append(result.beanResolutionNanos()).append(",\n")
      .append("        \"springContextShutdownNanos\": ").append(result.shutdownNanos()).append(",\n")
      .append("        \"remainingRendererWorkerThreads\": ").append(result.remainingRendererWorkerThreads()).append(",\n")
      .append("        \"remainingBenchmarkCallerThreads\": ").append(result.remainingCallerThreads()).append("\n")
      .append("      },\n")
      .append("      \"workloads\": [\n");
    for (int i = 0; i < result.workloads().size(); i++) {
      appendWorkloadJson(json, result.workloads().get(i));
      if (i + 1 < result.workloads().size()) json.append(",");
      json.append("\n");
    }
    json.append("      ]\n")
      .append("    }");
  }

  private static void appendWorkloadJson(StringBuilder json, WorkloadResult result) {
    json.append("        {\n")
      .append("          \"workloadId\": ").append(quote(result.workloadId())).append(",\n")
      .append("          \"outputFormat\": ").append(quote(result.outputFormat())).append(",\n")
      .append("          \"cacheMode\": ").append(quote(result.cacheMode())).append(",\n")
      .append("          \"requestCounts\": {\n")
      .append("            \"offered\": ").append(result.offeredRequests()).append(",\n")
      .append("            \"successful\": ").append(result.successfulRequests()).append(",\n")
      .append("            \"failed\": ").append(result.failedRequests()).append(",\n")
      .append("            \"preloadOffered\": ").append(result.preloadOffered()).append(",\n")
      .append("            \"preloadSuccessful\": ").append(result.preloadOffered() - result.preloadFailed()).append(",\n")
      .append("            \"preloadFailed\": ").append(result.preloadFailed()).append(",\n")
      .append("            \"warmupOffered\": ").append(result.warmupSuccessful() + result.warmupFailed()).append(",\n")
      .append("            \"warmupSuccessful\": ").append(result.warmupSuccessful()).append(",\n")
      .append("            \"warmupFailed\": ").append(result.warmupFailed()).append("\n")
      .append("          },\n")
      .append("          \"measurementSkipped\": ").append(result.measurementSkipped()).append(",\n")
      .append("          \"measurementElapsedNanos\": ").append(result.measurementElapsedNanos()).append(",\n")
      .append("          \"successfulThroughputPerSecond\": ").append(decimal(result.successfulThroughputPerSecond())).append(",\n")
      .append("          \"latencyNanos\": {\n")
      .append("            \"min\": ").append(numberOrNull(result.minimumLatencyNanos())).append(",\n")
      .append("            \"mean\": ").append(decimal(result.meanLatencyNanos())).append(",\n")
      .append("            \"p50\": ").append(numberOrNull(result.percentile(0.50))).append(",\n")
      .append("            \"p90\": ").append(numberOrNull(result.percentile(0.90))).append(",\n")
      .append("            \"p95\": ").append(numberOrNull(result.percentile(0.95))).append(",\n")
      .append("            \"p99\": ").append(numberOrNull(result.percentile(0.99))).append(",\n")
      .append("            \"max\": ").append(numberOrNull(result.maximumLatencyNanos())).append("\n")
      .append("          },\n")
      .append("          \"compilerCounters\": {\n")
      .append("            \"compilationCountBefore\": ").append(result.compilationCountBefore()).append(",\n")
      .append("            \"compilationCountAfter\": ").append(result.compilationCountAfter()).append(",\n")
      .append("            \"compilationCountDelta\": ").append(result.compilationCountAfter() - result.compilationCountBefore()).append(",\n")
      .append("            \"cacheHitCountBefore\": ").append(result.cacheHitsBefore()).append(",\n")
      .append("            \"cacheHitCountAfter\": ").append(result.cacheHitsAfter()).append(",\n")
      .append("            \"cacheHitCountDelta\": ").append(result.cacheHitsAfter() - result.cacheHitsBefore()).append(",\n")
      .append("            \"cacheSizeBefore\": ").append(result.cacheSizeBefore()).append(",\n")
      .append("            \"cacheSizeAfter\": ").append(result.cacheSizeAfter()).append("\n")
      .append("          },\n")
      .append("          \"latencySamplesNanos\": ").append(longArray(result.latencySamples())).append(",\n")
      .append("          \"firstFailure\": ").append(quoteOrNull(result.firstFailure())).append(",\n")
      .append("          \"failureDetails\": ").append(stringArray(result.failureDetails())).append("\n")
      .append("        }");
  }

  private static String createSummary(String runId, String status, List<Integer> levels,
      int warmupIterations, int measurementIterations, List<ConcurrencyResult> results) {
    StringBuilder summary = new StringBuilder("# JEXL-007.4.3.3 — Concurrent Workload\n\n")
      .append("- **Run ID:** ").append(runId).append("\n")
      .append("- **Status:** ").append(status).append("\n")
      .append("- **Concurrency levels:** ").append(levels).append("\n")
      .append("- **Warm-up iterations/worker/workload:** ").append(warmupIterations).append("\n")
      .append("- **Measurement iterations/worker/workload:** ").append(measurementIterations).append("\n\n")
      .append("| Concurrency | Workload | Cache mode | Preload failed | Warm-up failed | Measurement successful | Measurement failed | Mean latency (µs) | p95 (µs) | Throughput (/s) |\n")
      .append("|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|\n");
    for (ConcurrencyResult concurrency : results) {
      for (WorkloadResult workload : concurrency.workloads()) {
        summary.append('|').append(concurrency.concurrency()).append('|')
          .append(workload.workloadId()).append('|').append(workload.cacheMode()).append('|')
          .append(workload.preloadFailed()).append('|').append(workload.warmupFailed()).append('|')
          .append(workload.successfulRequests()).append('|').append(workload.failedRequests()).append('|')
          .append(workload.latencySamples().isEmpty() ? "n/a" : decimal(workload.meanLatencyNanos() / 1_000.0)).append('|')
          .append(workload.latencySamples().isEmpty() ? "n/a" : decimal(workload.percentile(0.95) / 1_000.0)).append('|')
          .append(decimal(workload.successfulThroughputPerSecond())).append("|\n");
      }
    }
    return summary.append("\nThe table reports measurement-phase requests only. Warm-up and preload counts are reported separately in `workload-results.json`; a failed preload or warm-up skips measurement for that workload and marks the run FAILED. Failure details identify phase, workload, worker and iteration. Renderer execution capacity is set to caller concurrency for each level, so this workload does not test saturation. The original property-derived capacity is retained in JSON for comparison.\n").toString();
  }

  private static void validateArguments(List<Integer> levels, int warmup, int measurement,
      int startTimeout, int completionTimeout) {
    if (levels == null || levels.isEmpty() || levels.stream().anyMatch(level -> level == null || level <= 0)
        || levels.stream().distinct().count() != levels.size()) {
      throw new IllegalArgumentException("concurrencyLevels must contain unique positive integers");
    }
    if (warmup < 0 || measurement <= 0 || startTimeout <= 0 || completionTimeout <= 0) {
      throw new IllegalArgumentException("warm-up must be non-negative; measurement and timeouts must be positive");
    }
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

  private static List<Integer> integerListProperty(String name, List<Integer> defaultValue) {
    String value = System.getProperty(name);
    if (value == null || value.isBlank()) return defaultValue;
    try {
      return java.util.Arrays.stream(value.split(","))
        .map(String::trim).map(Integer::parseInt).toList();
    } catch (NumberFormatException exception) {
      throw new IllegalArgumentException(name + " must be a comma-separated integer list", exception);
    }
  }

  private static int awaitNoThreads(String prefix, long timeoutMillis) {
    long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
    int remaining;
    do {
      remaining = countThreads(prefix);
      if (remaining == 0) return 0;
      try {
        Thread.sleep(10L);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        return countThreads(prefix);
      }
    } while (System.nanoTime() < deadline);
    return remaining;
  }

  private static int countThreads(String prefix) {
    return (int) Thread.getAllStackTraces().keySet().stream()
      .filter(Thread::isAlive).filter(thread -> thread.getName().startsWith(prefix)).count();
  }

  private static void requireSame(Object first, Object second, String message) {
    if (first != second) throw new IllegalStateException(message);
  }

  private static String numberOrNull(long value) { return value < 0 ? "null" : Long.toString(value); }
  private static String decimal(double value) {
    return Double.isFinite(value) ? String.format(java.util.Locale.ROOT, "%.3f", value) : "null";
  }
  private static String quoteOrNull(String value) { return value == null ? "null" : quote(value); }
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
        default -> { if (character < 0x20) result.append(String.format("\\u%04x", (int) character)); else result.append(character); }
      }
    }
    return result.append('"').toString();
  }
  private static String stringArray(List<String> values) {
    return values.stream().map(IntegrationConcurrentWorkload::quote)
      .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
  }
  private static String integerArray(List<Integer> values) {
    return values.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", ", "[", "]"));
  }
  private static String longArray(List<Long> values) {
    return values.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", ", "[", "]"));
  }

  @Configuration(proxyBeanMethods = false)
  @Import(JexlSpringConfiguration.class)
  public static class ConcurrentBenchmarkSpringConfiguration {
    @Bean
    @Primary
    public ResourceControlConfig concurrentBenchmarkResourceControlConfig(
        @Qualifier("resourceControlConfig") ResourceControlConfig base,
        @Value("${jexl.integration.renderer-capacity}") int rendererCapacity) {
      return new ResourceControlConfig(base.maxExpressionLength(), base.maxContextVariables(),
        base.maxContextStringLength(), base.maxContextNestingDepth(), base.maxCollectionEntries(),
        base.maxExpressionNestingDepth(), base.maxExpressionTokens(), base.maxExpressionOperators(),
        base.maxRenderedOutputLength(), base.executionTimeout(), rendererCapacity,
        base.maxTemplateIterations());
    }
  }

  private record Request(String template, String expectedOutput, RenderingContext context,
      int workerIndex, int iteration) { }
  private record Workload(String id, String outputFormat, String cacheMode,
      BiFunction<Integer, Integer, Request> requestFactory) { }
  private record WorkerResult(long successfulRequests, long failedRequests,
      List<Long> latencySamples, String firstFailure, List<String> failureDetails) { }
  private record PhaseResult(long successfulRequests, long failedRequests, long elapsedNanos,
      List<Long> latencySamples, String firstFailure, List<String> failureDetails,
      int remainingCallerThreads) { }
  private record WorkloadResult(String workloadId, String outputFormat, String cacheMode,
      long offeredRequests, long successfulRequests, long failedRequests,
      long measurementElapsedNanos, List<Long> latencySamples,
      long compilationCountBefore, long compilationCountAfter,
      long cacheHitsBefore, long cacheHitsAfter, long cacheSizeBefore, long cacheSizeAfter,
      String firstFailure, long preloadOffered, long preloadFailed,
      long warmupSuccessful, long warmupFailed, boolean measurementSkipped,
      List<String> failureDetails, int remainingCallerThreads) {
    private WorkloadResult {
      latencySamples = latencySamples.stream().sorted(Comparator.naturalOrder()).toList();
      failureDetails = List.copyOf(failureDetails);
    }
    long minimumLatencyNanos() { return latencySamples.isEmpty() ? -1L : latencySamples.get(0); }
    long maximumLatencyNanos() { return latencySamples.isEmpty() ? -1L : latencySamples.get(latencySamples.size() - 1); }
    double meanLatencyNanos() {
      return latencySamples.isEmpty() ? Double.NaN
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
  private record ConcurrencyResult(int concurrency, long offeredRequests,
      long successfulRequests, long failedRequests, long startupNanos, long beanResolutionNanos,
      long shutdownNanos, int rendererCapacity, int sourceConfiguredCapacity,
      long executionTimeoutMillis, int compilerCacheCapacity,
      int remainingRendererWorkerThreads, int remainingCallerThreads,
      List<WorkloadResult> workloads) { }
  record RunResult(String runId, String status, Path reportPath) { }
}
