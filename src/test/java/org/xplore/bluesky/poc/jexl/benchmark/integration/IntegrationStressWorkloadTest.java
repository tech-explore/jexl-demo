package org.xplore.bluesky.poc.jexl.benchmark.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntegrationStressWorkloadTest {
  @TempDir
  Path temporaryDirectory;

  @Test
  void executesSustainedBurstSaturationAndRecoveryWithReconciledOutcomes() throws Exception {
    IntegrationStressWorkload.RunResult result = IntegrationStressWorkload.execute(
      temporaryDirectory, 1, 100, 8, 5, 30);

    assertEquals("SUCCESS", result.status());
    assertTrue(Files.exists(result.reportPath()));

    String report = Files.readString(result.reportPath());
    assertTrue(report.contains("\"workItem\": \"JEXL-007.4.3.3\""));
    assertTrue(report.contains("\"reportType\": \"STRESS_PHASES\""));
    assertTrue(report.contains("\"name\": \"SUSTAINED\""));
    assertTrue(report.contains("\"name\": \"BURST\""));
    assertTrue(report.contains("\"name\": \"SATURATION\""));
    assertTrue(report.contains("\"name\": \"RECOVERY\""));
    assertTrue(report.contains("\"reconciled\": true"));
    assertTrue(report.contains("},\n  \"phases\": [\n"),
      "JSON report must contain actual line breaks between structural elements");
    assertFalse(report.contains("},\\n  \"phases\": [\\n"),
      "JSON report must not contain literal backslash-n sequences between structural elements");
    assertTrue(report.contains("\"remainingRendererWorkerThreads\": 0"));
    assertTrue(report.contains("\"remainingBenchmarkCallerThreads\": 0"));

    String summary = Files.readString(result.reportPath().getParent().resolve("stress-summary.md"));
    assertTrue(summary.contains("Timed out"));
    assertTrue(summary.contains("Rejected"));
  }

  @Test
  void rejectsInvalidStressParametersBeforeCreatingAContext() {
    assertThrows(IllegalArgumentException.class, () -> IntegrationStressWorkload.execute(
      temporaryDirectory, 0, 100, 8, 5, 30));
    assertThrows(IllegalArgumentException.class, () -> IntegrationStressWorkload.execute(
      temporaryDirectory, 1, 100, 1, 5, 30));
    assertThrows(IllegalArgumentException.class, () -> IntegrationStressWorkload.execute(
      temporaryDirectory, 1, 100, 8, 0, 30));
  }
}
