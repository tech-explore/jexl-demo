package org.xplore.bluesky.poc.jexl.benchmark.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntegrationSingleThreadWorkloadTest {
  @TempDir
  Path temporaryDirectory;

  @Test
  void executesAllDeterministicWorkloadsSequentiallyAndWritesEvidence() throws Exception {
    IntegrationSingleThreadWorkload.RunResult result =
      IntegrationSingleThreadWorkload.execute(temporaryDirectory, 2, 5);

    Assertions.assertEquals("SUCCESS", result.status());
    Assertions.assertTrue(Files.exists(result.reportPath()));

    String report = Files.readString(result.reportPath());
    Assertions.assertTrue(report.contains("\"workItem\": \"JEXL-007.4.3.2\""));
    Assertions.assertTrue(report.contains("\"mode\": \"SINGLE_THREAD_SEQUENTIAL\""));
    Assertions.assertTrue(report.contains("\"workloadId\": \"TXT-03-INTERPOLATION-COLD\""));
    Assertions.assertTrue(report.contains("\"workloadId\": \"TXT-05-ITERATION\""));
    Assertions.assertTrue(report.contains("\"workloadId\": \"HTML-01-INTERPOLATION\""));
    Assertions.assertTrue(report.contains("\"offered\": 5"));
    Assertions.assertTrue(report.contains("\"successful\": 5"));
    Assertions.assertTrue(report.contains("\"failed\": 0"));
    Assertions.assertTrue(Files.exists(result.reportPath().getParent().resolve("summary.md")));
  }

  @Test
  void rejectsInvalidIterationCountsBeforeStartingSpring() {
    org.junit.jupiter.api.Assertions.assertThrows(
      IllegalArgumentException.class,
      () -> IntegrationSingleThreadWorkload.execute(temporaryDirectory, -1, 5));
    org.junit.jupiter.api.Assertions.assertThrows(
      IllegalArgumentException.class,
      () -> IntegrationSingleThreadWorkload.execute(temporaryDirectory, 0, 0));
  }
}
