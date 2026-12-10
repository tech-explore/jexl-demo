package org.xplore.bluesky.poc.jexl.benchmark.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntegrationConcurrentWorkloadTest {
  @TempDir
  Path temporaryDirectory;

  @Test
  void executesAllWorkloadsAtEveryConcurrencyLevelAndWritesEvidence() throws Exception {
    IntegrationConcurrentWorkload.RunResult result = IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 2, 4, 8), 2, 3, 10, 30);

    assertEquals("SUCCESS", result.status());
    assertTrue(Files.exists(result.reportPath()));

    String report = Files.readString(result.reportPath());
    assertTrue(report.contains("\"workItem\": \"JEXL-007.4.3.3\""));
    assertTrue(report.contains("\"mode\": \"CONCURRENT_RENDERING\""));
    assertTrue(report.contains("\"concurrency\": 1"));
    assertTrue(report.contains("\"concurrency\": 2"));
    assertTrue(report.contains("\"concurrency\": 4"));
    assertTrue(report.contains("\"concurrency\": 8"));
    assertTrue(report.contains("\"workloadId\": \"TXT-03-INTERPOLATION-COLD\""));
    assertTrue(report.contains("\"workloadId\": \"TXT-05-ITERATION\""));
    assertTrue(report.contains("\"workloadId\": \"HTML-01-INTERPOLATION\""));
    assertTrue(report.contains("\"rendererMaxConcurrentEvaluations\": 8"));
    assertTrue(report.contains("\"failed\": 0"));
    assertTrue(report.contains("\"preloadOffered\":"));
    assertTrue(report.contains("\"preloadSuccessful\":"));
    assertTrue(report.contains("\"warmupOffered\":"));
    assertTrue(report.contains("\"measurementSkipped\": false"));
    assertTrue(report.contains("\"failureDetails\": []"));
    assertTrue(report.contains("\"latencySamplesNanos\": ["));
    Path summaryPath = result.reportPath().getParent().resolve("summary.md");
    assertTrue(Files.exists(summaryPath));
    String summary = Files.readString(summaryPath);
    assertTrue(summary.contains("Preload failed"));
    assertTrue(summary.contains("Warm-up failed"));
  }

  @Test
  void rejectsInvalidWorkloadParametersBeforeStartingSpring() {
    assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(), 1, 1, 10, 30));
    assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 1), 1, 1, 10, 30));
    assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(0, 2), 1, 1, 10, 30));
    assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 2), -1, 1, 10, 30));
    assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 2), 1, 0, 10, 30));
  }
}
