package org.xplore.bluesky.poc.jexl.benchmark.integration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.MapPropertySource;
import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionRejectedException;
import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionTimeoutException;
import org.xplore.bluesky.poc.jexl.resource.ResourceControlConfig;
import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

/**
 * Supplementary sustained, burst, saturation and recovery runner for JEXL-007.4.3.3.
 * Caller-side work is bounded; every offered render receives one terminal outcome.
 */
public final class IntegrationStressWorkload {
  private static final DateTimeFormatter RUN_STAMP =
    DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
  private static final String CALLER_PREFIX = "jexl-stress-caller-";
  private static final String LIGHT_TEMPLATE = "${requestId}";
  private static final String HEAVY_TEMPLATE =
    "$$for (var outer : outerItems)\n$$for (var item : items)\n${item}\n$$endfor\n$$endfor\n";
  private static final List<String> ITEMS = java.util.Collections.nCopies(100, "x");
  private static final List<Integer> OUTER_ITEMS = java.util.Collections.nCopies(9, 1);
  private static final String HEAVY_EXPECTED = "x\n".repeat(900);

  private IntegrationStressWorkload() { }

  public static void main(String[] args) throws Exception {
    int capacity = integerProperty("jexl.integration.stress.rendererCapacity", 4);
    long sustainedMillis = integerProperty("jexl.integration.stress.sustainedMillis", 10_000);
    int burstMultiplier = integerProperty("jexl.integration.stress.burstMultiplier", 8);
    int recoveryRequests = integerProperty("jexl.integration.stress.recoveryRequests", capacity * 5);
    int completionTimeoutSeconds = integerProperty("jexl.integration.stress.completionTimeoutSeconds", 60);
    String runId = System.getProperty("jexl.integration.stress.runId");
    RunResult result = execute(Path.of("benchmark-results", "integration-load", "runs"),
      capacity, sustainedMillis, burstMultiplier, recoveryRequests, completionTimeoutSeconds, runId);
    System.out.println("Stress workload status: " + result.status());
    System.out.println("Run ID: " + result.runId());
    System.out.println("Report: " + result.reportPath());
    if (!"SUCCESS".equals(result.status())) {
      throw new IllegalStateException("Stress workload did not meet functional acceptance; inspect "
        + result.reportPath());
    }
  }

  static RunResult execute(Path reportRoot, int capacity, long sustainedMillis,
      int burstMultiplier, int recoveryRequests, int completionTimeoutSeconds) throws IOException {
    return execute(reportRoot, capacity, sustainedMillis, burstMultiplier,
      recoveryRequests, completionTimeoutSeconds, null);
  }

  static RunResult execute(Path reportRoot, int capacity, long sustainedMillis,
      int burstMultiplier, int recoveryRequests, int completionTimeoutSeconds,
      String requestedRunId) throws IOException {
    validate(capacity, sustainedMillis, burstMultiplier, recoveryRequests, completionTimeoutSeconds);
    String runId = requestedRunId == null || requestedRunId.isBlank()
      ? RUN_STAMP.format(Instant.now()) + "-" + UUID.randomUUID().toString().substring(0, 8)
      : requestedRunId;
    if (!runId.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")) {
      throw new IllegalArgumentException("Invalid stress run ID");
    }
    Path runDirectory = reportRoot.resolve(runId);
    if (requestedRunId != null && !Files.isRegularFile(runDirectory.resolve("workload-results.json"))) {
      throw new IllegalArgumentException(
        "A supplied run ID must identify an existing controlled-concurrency workload-results.json");
    }
    if (requestedRunId != null && Files.exists(runDirectory.resolve("stress-workload-results.json"))) {
      throw new IllegalArgumentException("A stress report already exists for the supplied run ID");
    }
    Files.createDirectories(runDirectory);
    Instant started = Instant.now();
    List<PhaseResult> phases = new ArrayList<>();
    String failure = null;
    String status = "SUCCESS";
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.getEnvironment().getPropertySources().addFirst(new MapPropertySource(
      "jexlStressWorkload", Map.of("jexl.integration.stress.renderer-capacity", capacity)));
    ExpressionTemplateRenderer renderer = null;
    int remainingRendererThreads = -1;
    int remainingCallerThreads = -1;
    long startupNanos = -1;
    long shutdownNanos = -1;
    try {
      long startup = System.nanoTime();
      context.register(StressSpringConfiguration.class);
      context.refresh();
      startupNanos = System.nanoTime() - startup;
      ResourceControlConfig config = context.getBean(
        "stressResourceControlConfig", ResourceControlConfig.class);
      renderer = context.getBean(ExpressionTemplateRenderer.class);
      if (config.maxConcurrentEvaluations() != capacity) {
        throw new IllegalStateException("Stress renderer capacity does not match requested capacity");
      }

      phases.add(runSustained(renderer, config, capacity, sustainedMillis));
      int burstSize = Math.multiplyExact(capacity, burstMultiplier);
      phases.add(runBurst(renderer, config, capacity, burstSize, completionTimeoutSeconds, "BURST"));
      phases.add(runBurst(renderer, config, capacity, burstSize, completionTimeoutSeconds, "SATURATION"));
      phases.add(runRecovery(renderer, config, capacity, recoveryRequests, completionTimeoutSeconds));
      for (PhaseResult phase : phases) {
        if (!phase.reconciled()) throw new IllegalStateException(
          "Outcome reconciliation failed for phase " + phase.name());
      }
      PhaseResult saturation = phases.stream()
        .filter(phase -> phase.name().equals("SATURATION")).findFirst().orElseThrow();
      if (saturation.rejected() == 0) {
        status = "FAILED";
        failure = "Saturation phase did not observe renderer admission rejection";
      }
      PhaseResult recovery = phases.stream()
        .filter(phase -> phase.name().equals("RECOVERY")).findFirst().orElseThrow();
      if (recovery.successful() != recovery.offered() || recovery.failed() != 0
          || recovery.rejected() != 0 || recovery.timedOut() != 0 || recovery.cancelled() != 0) {
        status = "FAILED";
        failure = "Recovery phase did not complete every known-good request successfully";
      }
      if (phases.stream().anyMatch(phase -> phase.failed() > 0 || phase.cancelled() > 0)) {
        status = "FAILED";
        failure = "One or more stress requests failed or were cancelled";
      }
      if (phases.stream().anyMatch(phase -> phase.remainingCallerThreads() > 0)) {
        status = "FAILED";
        failure = "Stress caller threads remained after phase completion";
      }
    } catch (Exception exception) {
      status = "FAILED";
      failure = exception.getClass().getName() + ": " + exception.getMessage();
    } finally {
      long shutdown = System.nanoTime();
      context.close();
      shutdownNanos = System.nanoTime() - shutdown;
      remainingRendererThreads = awaitNoThreads("jexl-evaluation-", 2_000);
      remainingCallerThreads = awaitNoThreads(CALLER_PREFIX, 2_000);
      if (remainingRendererThreads > 0 || remainingCallerThreads > 0) {
        status = "FAILED";
        failure = "Thread cleanup failed; renderer=" + remainingRendererThreads
          + ", caller=" + remainingCallerThreads;
      }
    }
    Instant completed = Instant.now();
    Path report = runDirectory.resolve("stress-workload-results.json");
    Files.writeString(report, createReport(runId, status, started, completed, capacity,
      sustainedMillis, burstMultiplier, recoveryRequests, startupNanos, shutdownNanos,
      remainingRendererThreads, remainingCallerThreads, phases, failure), StandardCharsets.UTF_8);
    Files.writeString(runDirectory.resolve("stress-summary.md"),
      createSummary(runId, status, phases, failure), StandardCharsets.UTF_8);
    return new RunResult(runId, status, report);
  }

  private static PhaseResult runSustained(ExpressionTemplateRenderer renderer,
      ResourceControlConfig config, int capacity, long durationMillis) {
    AtomicLong offered = new AtomicLong();
    AtomicLong successful = new AtomicLong();
    AtomicLong rejected = new AtomicLong();
    AtomicLong timedOut = new AtomicLong();
    AtomicLong cancelled = new AtomicLong();
    AtomicLong failed = new AtomicLong();
    AtomicLong deadline = new AtomicLong();
    long started = 0L;
    ThreadPoolExecutor callers = callerPool(capacity);
    CountDownLatch ready = new CountDownLatch(capacity);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<?>> futures = new ArrayList<>();
    for (int worker = 0; worker < capacity; worker++) {
      futures.add(callers.submit(() -> {
        ready.countDown();
        await(start);
        while (System.nanoTime() < deadline.get()) {
          long id = offered.getAndIncrement();
          classify(render(renderer, config, LIGHT_TEMPLATE,
            "stress-" + id, "stress-" + id), successful, rejected, timedOut, cancelled, failed);
          LockSupportSupport.pause(1);
        }
      }));
    }
    try {
      if (!ready.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Sustained workers not ready");
      started = System.nanoTime();
      deadline.set(started + TimeUnit.MILLISECONDS.toNanos(durationMillis));
      start.countDown();
      awaitFutures(futures, Math.max(60, (int) (durationMillis / 1000) + 10));
    } catch (Exception exception) {
      failed.incrementAndGet();
    } finally {
      callers.shutdownNow();
    }
    int remaining = awaitNoThreads(CALLER_PREFIX, 2_000);
    long elapsed = started == 0L ? 0L : System.nanoTime() - started;
    return result("SUSTAINED", offered.get(), successful.get(), rejected.get(), timedOut.get(),
      cancelled.get(), failed.get(), elapsed, capacity, remaining);
  }

  private static PhaseResult runBurst(ExpressionTemplateRenderer renderer, ResourceControlConfig config,
      int capacity, int burstSize, int timeoutSeconds, String name) {
    AtomicLong successful = new AtomicLong();
    AtomicLong rejected = new AtomicLong();
    AtomicLong timedOut = new AtomicLong();
    AtomicLong cancelled = new AtomicLong();
    AtomicLong failed = new AtomicLong();
    ThreadPoolExecutor callers = callerPool(burstSize);
    CountDownLatch ready = new CountDownLatch(burstSize);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<?>> futures = new ArrayList<>(burstSize);
    long started = System.nanoTime();
    for (int i = 0; i < burstSize; i++) {
      futures.add(callers.submit(() -> {
        ready.countDown();
        await(start);
        classify(render(renderer, config, HEAVY_TEMPLATE, "x", HEAVY_EXPECTED),
          successful, rejected, timedOut, cancelled, failed);
      }));
    }
    try {
      if (!ready.await(10, TimeUnit.SECONDS)) throw new IllegalStateException(name + " workers not ready");
      start.countDown();
      awaitFutures(futures, timeoutSeconds);
    } catch (Exception exception) {
      failed.addAndGet(Math.max(0, burstSize - successful.get() - rejected.get()
        - timedOut.get() - cancelled.get() - failed.get()));
    } finally {
      callers.shutdownNow();
    }
    long elapsed = System.nanoTime() - started;
    int remaining = awaitNoThreads(CALLER_PREFIX, 2_000);
    return result(name, burstSize, successful.get(), rejected.get(), timedOut.get(),
      cancelled.get(), failed.get(), elapsed, capacity, remaining);
  }

  private static PhaseResult runRecovery(ExpressionTemplateRenderer renderer, ResourceControlConfig config,
      int capacity, int requests, int timeoutSeconds) {
    AtomicLong successful = new AtomicLong();
    AtomicLong rejected = new AtomicLong();
    AtomicLong timedOut = new AtomicLong();
    AtomicLong cancelled = new AtomicLong();
    AtomicLong failed = new AtomicLong();
    long started = System.nanoTime();
    for (int i = 0; i < requests; i++) {
      Outcome outcome = render(renderer, config, LIGHT_TEMPLATE, "recovery-" + i, "recovery-" + i);
      switch (outcome) {
        case SUCCESS -> successful.incrementAndGet();
        case REJECTED -> rejected.incrementAndGet();
        case TIMED_OUT -> timedOut.incrementAndGet();
        case CANCELLED -> cancelled.incrementAndGet();
        case FAILED -> failed.incrementAndGet();
      }
    }
    return result("RECOVERY", requests, successful.get(), rejected.get(), timedOut.get(),
      cancelled.get(), failed.get(), System.nanoTime() - started, capacity,
      awaitNoThreads(CALLER_PREFIX, timeoutSeconds * 1_000L));
  }

  private static Outcome render(ExpressionTemplateRenderer renderer, ResourceControlConfig config,
      String template, String value, String expected) {
    try {
      RenderingContext context = new RenderingContext(Map.of(
        "requestId", value, "items", ITEMS, "outerItems", OUTER_ITEMS), config);
      String actual = renderer.renderPlainText(template, context);
      return expected.equals(actual) ? Outcome.SUCCESS : Outcome.FAILED;
    } catch (ExpressionExecutionRejectedException exception) {
      return Outcome.REJECTED;
    } catch (ExpressionExecutionTimeoutException exception) {
      return Outcome.TIMED_OUT;
    } catch (java.util.concurrent.CancellationException exception) {
      return Outcome.CANCELLED;
    } catch (RuntimeException exception) {
      return Outcome.FAILED;
    }
  }

  private static void classify(Outcome outcome, AtomicLong successful, AtomicLong rejected,
      AtomicLong timedOut, AtomicLong cancelled, AtomicLong failed) {
    switch (outcome) {
      case SUCCESS -> successful.incrementAndGet();
      case REJECTED -> rejected.incrementAndGet();
      case TIMED_OUT -> timedOut.incrementAndGet();
      case CANCELLED -> cancelled.incrementAndGet();
      case FAILED -> failed.incrementAndGet();
    }
  }

  private static ThreadPoolExecutor callerPool(int size) {
    AtomicLong sequence = new AtomicLong();
    ThreadFactory factory = task -> new Thread(task, CALLER_PREFIX + sequence.incrementAndGet());
    return new ThreadPoolExecutor(size, size, 0, TimeUnit.MILLISECONDS,
      new ArrayBlockingQueue<>(size), factory, new ThreadPoolExecutor.AbortPolicy());
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(30, TimeUnit.SECONDS)) throw new IllegalStateException("Start barrier timed out");
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Caller interrupted at start barrier", exception);
    }
  }

  private static void awaitFutures(List<Future<?>> futures, int timeoutSeconds) throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
    for (Future<?> future : futures) {
      long remaining = deadline - System.nanoTime();
      if (remaining <= 0) throw new IllegalStateException("Caller completion deadline expired");
      try {
        future.get(remaining, TimeUnit.NANOSECONDS);
      } catch (ExecutionException exception) {
        throw new IllegalStateException("Caller task failed", exception.getCause());
      }
    }
  }

  private static PhaseResult result(String name, long offered, long successful, long rejected,
      long timedOut, long cancelled, long failed, long elapsed, int capacity, int remaining) {
    return new PhaseResult(name, offered, successful, rejected, timedOut, cancelled, failed,
      elapsed, capacity, remaining, offered == successful + rejected + timedOut + cancelled + failed);
  }

  private static String createReport(String runId, String status, Instant started, Instant completed,
      int capacity, long sustainedMillis, int burstMultiplier, int recoveryRequests,
      long startupNanos, long shutdownNanos, int rendererThreads, int callerThreads,
      List<PhaseResult> phases, String failure) {
    StringBuilder json = new StringBuilder("{\n")
      .append("  \"schemaVersion\": \"1.0\",\n")
      .append("  \"workItem\": \"JEXL-007.4.3.3\",\n")
      .append("  \"reportType\": \"STRESS_PHASES\",\n")
      .append("  \"runId\": ").append(quote(runId)).append(",\n")
      .append("  \"status\": ").append(quote(status)).append(",\n")
      .append("  \"startedAt\": ").append(quote(started.toString())).append(",\n")
      .append("  \"completedAt\": ").append(quote(completed.toString())).append(",\n")
      .append("  \"configuration\": {\"rendererCapacity\": ").append(capacity)
      .append(", \"sustainedDurationMillis\": ").append(sustainedMillis)
      .append(", \"burstMultiplier\": ").append(burstMultiplier)
      .append(", \"recoveryRequests\": ").append(recoveryRequests).append("},\n")
      .append("  \"lifecycle\": {\"springContextStartupNanos\": ").append(startupNanos)
      .append(", \"springContextShutdownNanos\": ").append(shutdownNanos)
      .append(", \"remainingRendererWorkerThreads\": ").append(rendererThreads)
      .append(", \"remainingBenchmarkCallerThreads\": ").append(callerThreads).append("},\n")
      .append("  \"jvmResources\": {\"heapUsedBytesAtReport\": ")
      .append(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory())
      .append(", \"maxHeapBytes\": ").append(Runtime.getRuntime().maxMemory())
      .append(", \"liveThreadsAtReport\": ").append(Thread.activeCount()).append("},\n")
      .append("  \"phases\": [\n");
    for (int i = 0; i < phases.size(); i++) {
      PhaseResult phase = phases.get(i);
      json.append("    {\"name\": ").append(quote(phase.name()))
        .append(", \"offered\": ").append(phase.offered())
        .append(", \"successful\": ").append(phase.successful())
        .append(", \"rejected\": ").append(phase.rejected())
        .append(", \"timedOut\": ").append(phase.timedOut())
        .append(", \"cancelled\": ").append(phase.cancelled())
        .append(", \"failed\": ").append(phase.failed())
        .append(", \"elapsedNanos\": ").append(phase.elapsedNanos())
        .append(", \"rendererCapacity\": ").append(phase.rendererCapacity())
        .append(", \"remainingCallerThreads\": ").append(phase.remainingCallerThreads())
        .append(", \"reconciled\": ").append(phase.reconciled()).append("}");
      if (i + 1 < phases.size()) json.append(',');
      json.append('\n');
    }
    return json.append("  ],\n  \"failure\": ").append(failure == null ? "null" : quote(failure))
      .append("\n}\n").toString();
  }

  private static String createSummary(String runId, String status, List<PhaseResult> phases, String failure) {
    StringBuilder summary = new StringBuilder("# JEXL-007.4.3.3 — Stress Phases\n\n")
      .append("- **Run ID:** ").append(runId).append("\n")
      .append("- **Status:** ").append(status).append("\n\n")
      .append("| Phase | Offered | Success | Rejected | Timed out | Cancelled | Failed | Reconciled |\n")
      .append("|---|---:|---:|---:|---:|---:|---:|---|\n");
    for (PhaseResult phase : phases) {
      summary.append('|').append(phase.name()).append('|').append(phase.offered())
        .append('|').append(phase.successful()).append('|').append(phase.rejected())
        .append('|').append(phase.timedOut()).append('|').append(phase.cancelled())
        .append('|').append(phase.failed()).append('|').append(phase.reconciled()).append("|\n");
    }
    summary.append("\nAll offered requests are classified as exactly one terminal outcome. ")
      .append("Timeout indicates the renderer deadline exception; cancellation is reported separately ")
      .append("and is not evidence that non-cooperative work terminated. Rejections are expected under saturation.\n");
    if (failure != null) summary.append("\n**Run failure:** ").append(failure).append("\n");
    return summary.toString();
  }

  private static void validate(int capacity, long sustainedMillis, int burstMultiplier,
      int recoveryRequests, int timeoutSeconds) {
    if (capacity <= 0 || capacity > 64 || sustainedMillis <= 0 || burstMultiplier < 2
        || burstMultiplier > 32 || recoveryRequests <= 0 || timeoutSeconds <= 0) {
      throw new IllegalArgumentException("Invalid stress workload parameters");
    }
  }

  private static int integerProperty(String name, int fallback) {
    String value = System.getProperty(name);
    if (value == null || value.isBlank()) return fallback;
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException exception) {
      throw new IllegalArgumentException(name + " must be an integer", exception);
    }
  }

  private static int awaitNoThreads(String prefix, long timeoutMillis) {
    long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
    int remaining;
    do {
      remaining = (int) Thread.getAllStackTraces().keySet().stream()
        .filter(Thread::isAlive).filter(thread -> thread.getName().startsWith(prefix)).count();
      if (remaining == 0) return 0;
      try {
        Thread.sleep(10);
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        return remaining;
      }
    } while (System.nanoTime() < deadline);
    return remaining;
  }

  private static String quote(String value) {
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
      .replace("\n", "\\n").replace("\r", "\\r") + "\"";
  }

  private enum Outcome { SUCCESS, REJECTED, TIMED_OUT, CANCELLED, FAILED }

  private record PhaseResult(String name, long offered, long successful, long rejected,
      long timedOut, long cancelled, long failed, long elapsedNanos, int rendererCapacity,
      int remainingCallerThreads, boolean reconciled) { }

  record RunResult(String runId, String status, Path reportPath) { }

  @Configuration(proxyBeanMethods = false)
  @Import(JexlSpringConfiguration.class)
  public static class StressSpringConfiguration {
    @Bean
    @Primary
    public ResourceControlConfig stressResourceControlConfig(
        @Qualifier("resourceControlConfig") ResourceControlConfig base,
        @Value("${jexl.integration.stress.renderer-capacity}") int capacity) {
      return new ResourceControlConfig(base.maxExpressionLength(), base.maxContextVariables(),
        base.maxContextStringLength(), base.maxContextNestingDepth(), base.maxCollectionEntries(),
        base.maxExpressionNestingDepth(), base.maxExpressionTokens(), base.maxExpressionOperators(),
        base.maxRenderedOutputLength(), base.executionTimeout(), capacity, base.maxTemplateIterations());
    }
  }

  private static final class LockSupportSupport {
    private static void pause(long millis) {
      try {
        Thread.sleep(millis);
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
      }
    }
  }
}
