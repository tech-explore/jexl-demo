package org.xplore.bluesky.poc.jexl.benchmark.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntegrationReportSupportTest {
  @TempDir
  Path temporaryDirectory;

  @Test
  void validatesReconciledWorkloadAndRejectsMismatchedCounts() {
    String valid = """
      {"schemaVersion":"1.1","workItem":"JEXL-007.4.3.2","reportingWorkItem":"JEXL-007.4.3.4","status":"SUCCESS",
       "workloads":[{"workloadId":"TXT-01-STATIC","requestCounts":{"offered":5,"successful":5,"failed":0},
       "measurementElapsedNanos":1000,"successfulThroughputPerSecond":5000000,
       "latencyNanos":{"min":10,"mean":20.0,"p50":20,"p95":30,"p99":30,"max":30},"firstFailure":null}]}
      """;
    Assertions.assertTrue(IntegrationReportSupport.validate(valid).isEmpty());
    String invalidCounts = valid.replace("\"failed\":0", "\"failed\":1");
    Assertions.assertFalse(IntegrationReportSupport.validate(invalidCounts).isEmpty());
    String invalidWorkItem = valid.replace("JEXL-007.4.3.4", "JEXL-007.4.3.2");
    Assertions.assertTrue(IntegrationReportSupport.validate(invalidWorkItem).stream()
      .anyMatch(issue -> issue.contains("reportingWorkItem")));
  }

  @Test
  void writesWorkloadCsvResourceSnapshotAndValidationArtifact() throws Exception {
    Path report = temporaryDirectory.resolve("workload-results.json");
    String json = """
      {"schemaVersion":"1.1","workItem":"JEXL-007.4.3.2","reportingWorkItem":"JEXL-007.4.3.4","status":"SUCCESS",
       "workloads":[{"workloadId":"TXT-01-STATIC","requestCounts":{"offered":2,"successful":2,"failed":0},
       "measurementElapsedNanos":1000,"successfulThroughputPerSecond":2000000,
       "latencyNanos":{"min":10,"mean":20.0,"p50":20,"p95":20,"p99":20,"max":30},"firstFailure":null}]}
      """;
    Files.writeString(report, json);
    Files.writeString(temporaryDirectory.resolve("summary.md"), "# Summary\n");

    IntegrationReportSupport.writeArtifacts(temporaryDirectory, report);

    String csv = Files.readString(temporaryDirectory.resolve("workload-summary.csv"));
    Assertions.assertTrue(csv.contains("TXT-01-STATIC"));
    Assertions.assertTrue(csv.contains(",2,2,0,1000,"));
    Assertions.assertTrue(Files.readString(temporaryDirectory.resolve("resource-samples.csv"))
      .contains("POST_RUN_REPORT_GENERATION"));
    Assertions.assertTrue(Files.readString(temporaryDirectory.resolve("report-validation.json"))
      .contains("\"valid\": true"));
    Assertions.assertTrue(Files.readString(temporaryDirectory.resolve("summary.md"))
      .contains("workload-summary.csv"));
  }
}
