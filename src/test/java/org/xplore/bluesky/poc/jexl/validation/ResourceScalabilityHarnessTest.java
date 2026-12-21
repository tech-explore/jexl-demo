package org.xplore.bluesky.poc.jexl.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionRejectedException;
import org.xplore.bluesky.poc.jexl.resource.ExpressionExecutionTimeoutException;
import org.xplore.bluesky.poc.jexl.spring.JexlSpringConfiguration;
import org.xplore.bluesky.poc.notification.rendering.ExpressionTemplateRenderer;
import org.xplore.bluesky.poc.notification.rendering.RenderingContext;

/** Finite JEXL-007.5 repeated-load harness; deliberately separate from JEXL-007.4.3. */
class ResourceScalabilityHarnessTest {
  private static final int WORKERS = Integer.getInteger("jexl.validation.workers", 4);
  private static final int OPERATIONS_PER_WORKER = Integer.getInteger("jexl.validation.operations", 2_000);
  private static final long SAMPLE_INTERVAL_MILLIS =
    Long.getLong("jexl.validation.sample-interval-ms", 100L);

  @Test
  void executesFiniteRepeatedLoadAndWritesPeriodicResourceEvidence() throws Exception {
    assertTrue(WORKERS > 0 && WORKERS <= 4,
      "Harness workers must be between 1 and production default capacity (4)");
    assertTrue(OPERATIONS_PER_WORKER > 0 && OPERATIONS_PER_WORKER <= 100_000,
      "Harness operation count must be finite and at most 100,000 per worker");
    assertTrue(SAMPLE_INTERVAL_MILLIS >= 25 && SAMPLE_INTERVAL_MILLIS <= 5_000,
      "Sample interval must be between 25 and 5,000 ms");

    Path outputDirectory = Path.of(System.getProperty("jexl.validation.output",
      "target/jexl-007.5/runs")).toAbsolutePath().normalize()
      .resolve(Instant.now().toString().replace(':', '-'));
    Files.createDirectories(outputDirectory);

    new ApplicationContextRunner()
      .withUserConfiguration(JexlSpringConfiguration.class)
      .run(context -> {
        assertNull(context.getStartupFailure());
        ExpressionTemplateRenderer renderer = context.getBean(ExpressionTemplateRenderer.class);
        executeLoad(renderer, outputDirectory);
      });
  }

  private static void executeLoad(ExpressionTemplateRenderer renderer, Path outputDirectory) {
    LongAdder offered = new LongAdder();
    LongAdder succeeded = new LongAdder();
    LongAdder failed = new LongAdder();
    LongAdder rejected = new LongAdder();
    LongAdder timedOut = new LongAdder();
    CountDownLatch ready = new CountDownLatch(WORKERS);
    CountDownLatch workloadStart = new CountDownLatch(1);
    CountDownLatch workloadDone = new CountDownLatch(1);
    CountDownLatch samplerReady = new CountDownLatch(1);
    AtomicLong samplingStartNanos = new AtomicLong();
    AtomicLong workloadStartNanos = new AtomicLong();
    AtomicReference<Instant> samplingStartedAt = new AtomicReference<>();
    AtomicReference<Throwable> samplerFailure = new AtomicReference<>();
    ResourceSampleStats sampleStats = new ResourceSampleStats();
    ExecutorService workers = Executors.newFixedThreadPool(WORKERS);
    Thread sampler = new Thread(() -> sampleUntilComplete(outputDirectory, samplerReady,
      workloadStart, workloadDone, samplingStartNanos, workloadStartNanos,
      samplingStartedAt, sampleStats, samplerFailure), "jexl-0075-resource-sampler");
    sampler.setDaemon(true);
    sampler.start();

    Instant harnessStartedAt = Instant.now();
    Instant workloadStartedAt = null;
    Instant workloadCompletedAt = null;
    long startedNanos = 0L;
    long completedNanos = 0L;

    try {
      if (!samplerReady.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Resource sampler did not initialize and capture its initial sample");
      }
      for (int worker = 0; worker < WORKERS; worker++) {
        final int workerId = worker;
        workers.submit(() -> {
          ready.countDown();
          try {
            workloadStart.await();
            for (int operation = 0; operation < OPERATIONS_PER_WORKER; operation++) {
              offered.increment();
              try {
                String result = renderer.render("worker=${worker} value=${value + 1}",
                  new RenderingContext(Map.of("worker", workerId, "value", operation)));
                if (result.equals("worker=" + workerId + " value=" + (operation + 1))) {
                  succeeded.increment();
                } else {
                  failed.increment();
                }
              } catch (ExpressionExecutionRejectedException exception) {
                rejected.increment();
              } catch (ExpressionExecutionTimeoutException exception) {
                timedOut.increment();
              } catch (RuntimeException exception) {
                failed.increment();
              }
            }
          } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            failed.increment();
          }
        });
      }
      if (!ready.await(10, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Load workers did not become ready");
      }

      startedNanos = System.nanoTime();
      workloadStartedAt = Instant.now();
      workloadStartNanos.set(startedNanos);
      workloadStart.countDown();
      workers.shutdown();
      if (!workers.awaitTermination(5, TimeUnit.MINUTES)) {
        workers.shutdownNow();
        throw new IllegalStateException("Finite load did not finish within five minutes");
      }
      completedNanos = System.nanoTime();
      workloadCompletedAt = Instant.now();
    } catch (Exception exception) {
      workers.shutdownNow();
      throw new IllegalStateException("JEXL-007.5 finite load failed", exception);
    } finally {
      workloadStart.countDown();
      workloadDone.countDown();
      try {
        sampler.join(10_000);
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
      }
      if (sampler.isAlive()) {
        sampler.interrupt();
        throw new IllegalStateException("Resource sampler did not terminate");
      }
    }

    if (samplerFailure.get() != null) {
      throw new IllegalStateException("Resource sampling failed", samplerFailure.get());
    }
    if (startedNanos == 0L || workloadStartedAt == null || workloadCompletedAt == null) {
      throw new IllegalStateException("Workload did not complete; resource evidence is invalid");
    }

    long elapsedNanos = completedNanos - startedNanos;
    long outstanding = offered.sum() - succeeded.sum() - failed.sum() - rejected.sum() - timedOut.sum();
    try {
      Files.writeString(outputDirectory.resolve("workload-summary.json"),
        "{\n"
          + "  \"workItem\": \"JEXL-007.5-RV-06\",\n"
          + "  \"harnessStartedAt\": \"" + harnessStartedAt + "\",\n"
          + "  \"samplingStartedAt\": \"" + samplingStartedAt.get() + "\",\n"
          + "  \"workloadStartedAt\": \"" + workloadStartedAt + "\",\n"
          + "  \"workloadCompletedAt\": \"" + workloadCompletedAt + "\",\n"
          + "  \"workers\": " + WORKERS + ",\n"
          + "  \"operationsPerWorker\": " + OPERATIONS_PER_WORKER + ",\n"
          + "  \"offered\": " + offered.sum() + ",\n"
          + "  \"succeeded\": " + succeeded.sum() + ",\n"
          + "  \"failed\": " + failed.sum() + ",\n"
          + "  \"rejected\": " + rejected.sum() + ",\n"
          + "  \"timedOut\": " + timedOut.sum() + ",\n"
          + "  \"outstanding\": " + outstanding + ",\n"
          + "  \"elapsedMillis\": " + TimeUnit.NANOSECONDS.toMillis(elapsedNanos) + ",\n"
          + "  \"throughputSuccessfulOpsPerSecond\": "
          + (succeeded.sum() * 1_000_000_000.0 / elapsedNanos) + ",\n"
          + "  \"accountingBalanced\": " + (outstanding == 0) + ",\n"
          + "  \"capacityRejectionsAreExpectedOutcomes\": true,\n"
          + "  \"resourceSampleCount\": " + sampleStats.sampleCount + ",\n"
          + "  \"periodicSamplesDuringWorkload\": " + sampleStats.periodicSamplesDuringWorkload + ",\n"
          + "  \"peakHeapUsedBytes\": " + sampleStats.peakHeapUsedBytes + ",\n"
          + "  \"peakLiveThreads\": " + sampleStats.peakLiveThreads + ",\n"
          + "  \"peakDaemonThreads\": " + sampleStats.peakDaemonThreads + ",\n"
          + "  \"maxProcessCpuLoad\": "
          + (sampleStats.maxProcessCpuLoad < 0.0 ? "null" : sampleStats.maxProcessCpuLoad) + "\n"
          + "}\n");
      Files.writeString(outputDirectory.resolve("run-metadata.json"),
        "{\n"
          + "  \"workItem\": \"JEXL-007.5-RV-06\",\n"
          + "  \"javaVersion\": \"" + escape(System.getProperty("java.version")) + "\",\n"
          + "  \"osName\": \"" + escape(System.getProperty("os.name")) + "\",\n"
          + "  \"osArch\": \"" + escape(System.getProperty("os.arch")) + "\",\n"
          + "  \"availableProcessors\": " + Runtime.getRuntime().availableProcessors() + ",\n"
          + "  \"maxHeapBytes\": " + Runtime.getRuntime().maxMemory() + ",\n"
          + "  \"sampleIntervalMillis\": " + SAMPLE_INTERVAL_MILLIS + ",\n"
          + "  \"sourceTreeSha256\": \"" + sourceTreeChecksum() + "\"\n"
          + "}\n");
    } catch (IOException exception) {
      throw new IllegalStateException("Could not write JEXL-007.5 run evidence", exception);
    }

    assertEquals((long) WORKERS * OPERATIONS_PER_WORKER, offered.sum());
    assertEquals(offered.sum(), succeeded.sum() + failed.sum() + rejected.sum() + timedOut.sum(),
      "Every offered operation must have exactly one terminal outcome");
    assertEquals(0, outstanding, "No offered operation may remain outstanding");
    assertTrue(succeeded.sum() > 0, "Finite workload must complete at least one operation successfully");
    assertEquals(0, failed.sum(), "Finite workload must not have unexpected execution failures");
    assertTrue(sampleStats.sampleCount >= 3,
      "Resource evidence must contain an initial, periodic, and final sample");
    assertTrue(sampleStats.periodicSamplesDuringWorkload > 0,
      "At least one periodic resource sample must overlap the active workload");
  }

  private static void sampleUntilComplete(Path outputDirectory, CountDownLatch samplerReady,
      CountDownLatch workloadStart, CountDownLatch workloadDone, AtomicLong samplingStartNanos,
      AtomicLong workloadStartNanos, AtomicReference<Instant> samplingStartedAt,
      ResourceSampleStats stats, AtomicReference<Throwable> samplerFailure) {
    Path samples = outputDirectory.resolve("resource-samples.csv");
    try (BufferedWriter writer = Files.newBufferedWriter(samples)) {
      writer.write("phase,timestamp,samplingElapsedMillis,workloadElapsedMillis,heapUsedBytes,heapCommittedBytes,heapMaxBytes,liveThreads,daemonThreads,processCpuLoad\n");
      samplingStartNanos.set(System.nanoTime());
      samplingStartedAt.set(Instant.now());
      sample(writer, "initial", samplingStartNanos.get(), workloadStartNanos.get(), stats);
      writer.flush();
      samplerReady.countDown();

      workloadStart.await();
      while (!workloadDone.await(SAMPLE_INTERVAL_MILLIS, TimeUnit.MILLISECONDS)) {
        sample(writer, "periodic", samplingStartNanos.get(), workloadStartNanos.get(), stats);
      }
      sample(writer, "final", samplingStartNanos.get(), workloadStartNanos.get(), stats);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      samplerFailure.compareAndSet(null, exception);
      samplerReady.countDown();
    } catch (IOException | RuntimeException exception) {
      samplerFailure.compareAndSet(null, exception);
      samplerReady.countDown();
    }
  }

  private static void sample(BufferedWriter writer, String phase, long samplingStartNanos,
      long workloadStartNanos, ResourceSampleStats stats) throws IOException {
    Runtime runtime = Runtime.getRuntime();
    ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
    com.sun.management.OperatingSystemMXBean osBean =
      ManagementFactory.getPlatformMXBean(com.sun.management.OperatingSystemMXBean.class);
    long used = runtime.totalMemory() - runtime.freeMemory();
    int liveThreads = threadBean.getThreadCount();
    int daemonThreads = threadBean.getDaemonThreadCount();
    double cpu = osBean == null ? Double.NaN : osBean.getProcessCpuLoad();
    long samplingElapsedMillis =
      TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - samplingStartNanos);
    String workloadElapsedMillis = workloadStartNanos == 0L ? ""
      : Long.toString(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - workloadStartNanos));
    writer.write(phase + "," + Instant.now() + "," + samplingElapsedMillis + ","
      + workloadElapsedMillis + "," + used + "," + runtime.totalMemory()
      + "," + runtime.maxMemory() + "," + liveThreads + "," + daemonThreads + "," + cpu + "\n");
    writer.flush();
    stats.record(phase, used, liveThreads, daemonThreads, cpu);
  }

  private static String sourceTreeChecksum() {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      Path root = Path.of("").toAbsolutePath().normalize();
      Path sourceRoot = root.resolve("src");
      try (var paths = Files.walk(sourceRoot)) {
        for (Path path : paths.filter(Files::isRegularFile)
          .sorted(Comparator.comparing(value -> root.relativize(value).toString())).toList()) {
          digest.update(root.relativize(path).toString().getBytes(StandardCharsets.UTF_8));
          digest.update(Files.readAllBytes(path));
        }
      }
      Path pom = root.resolve("pom.xml");
      digest.update("pom.xml".getBytes(StandardCharsets.UTF_8));
      digest.update(Files.readAllBytes(pom));
      return HexFormat.of().formatHex(digest.digest());
    } catch (Exception exception) {
      throw new IllegalStateException("Could not calculate source tree SHA-256", exception);
    }
  }

  private static String escape(String value) {
    return value.replace("\\", "\\\\").replace("\"", "\\\"");
  }

  private static final class ResourceSampleStats {
    private long sampleCount;
    private long periodicSamplesDuringWorkload;
    private long peakHeapUsedBytes;
    private int peakLiveThreads;
    private int peakDaemonThreads;
    private double maxProcessCpuLoad = -1.0;

    private synchronized void record(String phase, long heapUsedBytes, int liveThreads, int daemonThreads,
        double processCpuLoad) {
      sampleCount++;
      if ("periodic".equals(phase)) {
        periodicSamplesDuringWorkload++;
      }
      peakHeapUsedBytes = Math.max(peakHeapUsedBytes, heapUsedBytes);
      peakLiveThreads = Math.max(peakLiveThreads, liveThreads);
      peakDaemonThreads = Math.max(peakDaemonThreads, daemonThreads);
      if (Double.isFinite(processCpuLoad) && processCpuLoad >= 0.0) {
        maxProcessCpuLoad = Math.max(maxProcessCpuLoad, processCpuLoad);
      }
    }
  }
}
