package org.xplore.bluesky.poc.jexl.benchmark.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntegrationConcurrentWorkloadTest {
  @TempDir
  Path temporaryDirectory;

  @Test
  void executesAllWorkloadsAtEveryConcurrencyLevelAndWritesEvidence() throws Exception {
    IntegrationConcurrentWorkload.RunResult result = IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 2, 4, 8), 2, 3, 10, 30);

    Assertions.assertEquals("SUCCESS", result.status());
    Assertions.assertTrue(Files.exists(result.reportPath()));

    String report = Files.readString(result.reportPath());
    Assertions.assertTrue(report.contains("\"workItem\": \"JEXL-007.4.3.3\""));
    Assertions.assertTrue(report.contains("\"mode\": \"CONCURRENT_RENDERING\""));
    Assertions.assertTrue(report.contains("\"concurrency\": 1"));
    Assertions.assertTrue(report.contains("\"concurrency\": 2"));
    Assertions.assertTrue(report.contains("\"concurrency\": 4"));
    Assertions.assertTrue(report.contains("\"concurrency\": 8"));
    Assertions.assertTrue(report.contains("\"workloadId\": \"TXT-03-INTERPOLATION-COLD\""));
    Assertions.assertTrue(report.contains("\"workloadId\": \"TXT-05-ITERATION\""));
    Assertions.assertTrue(report.contains("\"workloadId\": \"HTML-01-INTERPOLATION\""));
    Assertions.assertTrue(report.contains("\"rendererMaxConcurrentEvaluations\": 8"));
    Assertions.assertTrue(report.contains("\"failed\": 0"));
    Assertions.assertTrue(report.contains("\"preloadOffered\":"));
    Assertions.assertTrue(report.contains("\"preloadSuccessful\":"));
    Assertions.assertTrue(report.contains("\"warmupOffered\":"));
    Assertions.assertTrue(report.contains("\"measurementSkipped\": false"));
    Assertions.assertTrue(report.contains("\"failureDetails\": []"));
    Assertions.assertTrue(report.contains("\"latencySamplesNanos\": ["));
    Path summaryPath = result.reportPath().getParent().resolve("summary.md");
    Assertions.assertTrue(Files.exists(summaryPath));
    String summary = Files.readString(summaryPath);
    Assertions.assertTrue(summary.contains("Preload failed"));
    Assertions.assertTrue(summary.contains("Warm-up failed"));
  }

  @Test
  void rejectsInvalidWorkloadParametersBeforeStartingSpring() {
    Assertions.assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(), 1, 1, 10, 30));
    Assertions.assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 1), 1, 1, 10, 30));
    Assertions.assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(0, 2), 1, 1, 10, 30));
    Assertions.assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 2), -1, 1, 10, 30));
    Assertions.assertThrows(IllegalArgumentException.class, () -> IntegrationConcurrentWorkload.execute(
      temporaryDirectory, List.of(1, 2), 1, 0, 10, 30));
  }
}
