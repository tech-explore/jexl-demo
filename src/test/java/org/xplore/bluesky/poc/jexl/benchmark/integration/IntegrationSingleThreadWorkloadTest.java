package org.xplore.bluesky.poc.jexl.benchmark.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntegrationSingleThreadWorkloadTest {
  @TempDir
  Path temporaryDirectory;

  @Test
  void executesAllDeterministicWorkloadsSequentiallyAndWritesEvidence() throws Exception {
    IntegrationSingleThreadWorkload.RunResult result =
      IntegrationSingleThreadWorkload.execute(temporaryDirectory, 2, 5);

    assertEquals("SUCCESS", result.status());
    assertTrue(Files.exists(result.reportPath()));

    String report = Files.readString(result.reportPath());
    assertTrue(report.contains("\"workItem\": \"JEXL-007.4.3.2\""));
    assertTrue(report.contains("\"mode\": \"SINGLE_THREAD_SEQUENTIAL\""));
    assertTrue(report.contains("\"workloadId\": \"TXT-03-INTERPOLATION-COLD\""));
    assertTrue(report.contains("\"workloadId\": \"TXT-05-ITERATION\""));
    assertTrue(report.contains("\"workloadId\": \"HTML-01-INTERPOLATION\""));
    assertTrue(report.contains("\"offered\": 5"));
    assertTrue(report.contains("\"successful\": 5"));
    assertTrue(report.contains("\"failed\": 0"));
    assertTrue(Files.exists(result.reportPath().getParent().resolve("summary.md")));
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
