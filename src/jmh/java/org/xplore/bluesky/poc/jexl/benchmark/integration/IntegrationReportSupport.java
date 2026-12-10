package org.xplore.bluesky.poc.jexl.benchmark.integration;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Produces common, derived CSV evidence and validates integration workload JSON reports. */
final class IntegrationReportSupport {
  private static final Pattern WORKLOAD = Pattern.compile(
    "\\{\\s*\\\"workloadId\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"(.*?)\\\"firstFailure\\\"\\s*:",
    Pattern.DOTALL);
  private static final Pattern FIELD = Pattern.compile("\\\"%s\\\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");

  private IntegrationReportSupport() { }

  static void writeArtifacts(Path runDirectory, Path reportPath) throws IOException {
    String json = Files.readString(reportPath, StandardCharsets.UTF_8);
    List<String> issues = validate(json);
    writeWorkloadCsv(runDirectory.resolve("workload-summary.csv"), json);
    writeResourceSnapshot(runDirectory.resolve("resource-samples.csv"));
    String validation = "{\n  \"reportSchemaVersion\": \"1.1\",\n  \"valid\": "
      + issues.isEmpty() + ",\n  \"validationTimestamp\": \"" + Instant.now()
      + "\",\n  \"issues\": " + jsonStrings(issues) + "\n}\n";
    Files.writeString(runDirectory.resolve("report-validation.json"), validation,
      StandardCharsets.UTF_8);
    Path summary = runDirectory.resolve("summary.md");
    Files.writeString(summary, "\n## Reporting artifacts\n\n"
      + "- Workload summary: `workload-summary.csv`\n"
      + "- Final JVM resource snapshot: `resource-samples.csv` (single post-run snapshot; not a time series)\n"
      + "- Report validation: `report-validation.json`\n"
      + "- Report validity: **" + (issues.isEmpty() ? "VALID" : "INVALID") + "**\n"
      + (issues.isEmpty() ? "" : "- Validation issues: " + String.join("; ", issues) + "\n"),
      StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
  }

  static List<String> validate(String json) {
    List<String> issues = new ArrayList<>();
    if (!Pattern.compile("\\\"schemaVersion\\\"\\s*:\\s*\\\"1\\.1\\\"").matcher(json).find()) issues.add("Unsupported or missing schemaVersion 1.1");
    if (!Pattern.compile("\\\"reportingWorkItem\\\"\\s*:\\s*\\\"JEXL-007\\.4\\.3\\.4\\\"").matcher(json).find()) issues.add("Missing or incorrect reportingWorkItem JEXL-007.4.3.4");
    if (!balancedJson(json)) issues.add("JSON structural delimiter validation failed");
    Matcher matcher = WORKLOAD.matcher(json);
    int count = 0;
    while (matcher.find()) {
      count++;
      String block = matcher.group(2);
      long offered = number(block, "offered", -1L);
      long successful = number(block, "successful", -1L);
      long failed = number(block, "failed", -1L);
      if (offered < 0 || successful < 0 || failed < 0 || offered != successful + failed) {
        issues.add("Request-count reconciliation failed for " + matcher.group(1));
      }
      long elapsed = number(block, "measurementElapsedNanos", -1L);
      if (elapsed < 0) issues.add("Missing or invalid measurement duration for " + matcher.group(1));
    }
    if (count == 0) issues.add("No workload records found");
    return List.copyOf(issues);
  }

  private static void writeWorkloadCsv(Path path, String json) throws IOException {
    StringBuilder csv = new StringBuilder("concurrency,workload_id,offered,successful,failed,measurement_elapsed_nanos,successful_throughput_per_second,min_latency_nanos,mean_latency_nanos,p50_latency_nanos,p95_latency_nanos,p99_latency_nanos,max_latency_nanos\n");
    Matcher matcher = WORKLOAD.matcher(json);
    while (matcher.find()) {
      String block = matcher.group(2);
      int concurrency = -1;
      int concurrencyPosition = json.lastIndexOf("\"concurrency\":", matcher.start());
      if (concurrencyPosition >= 0) {
        Matcher c = Pattern.compile("\\\"concurrency\\\"\\s*:\\s*(\\d+)").matcher(json.substring(concurrencyPosition));
        if (c.find()) concurrency = Integer.parseInt(c.group(1));
      }
      csv.append(concurrency).append(',').append(csv(matcher.group(1))).append(',')
        .append(number(block, "offered", -1)).append(',')
        .append(number(block, "successful", -1)).append(',')
        .append(number(block, "failed", -1)).append(',')
        .append(number(block, "measurementElapsedNanos", -1)).append(',')
        .append(decimal(block, "successfulThroughputPerSecond")).append(',')
        .append(number(block, "min", -1)).append(',')
        .append(decimal(block, "mean")).append(',')
        .append(number(block, "p50", -1)).append(',')
        .append(number(block, "p95", -1)).append(',')
        .append(number(block, "p99", -1)).append(',')
        .append(number(block, "max", -1)).append('\n');
    }
    Files.writeString(path, csv, StandardCharsets.UTF_8);
  }

  private static void writeResourceSnapshot(Path path) throws IOException {
    var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
    var threads = ManagementFactory.getThreadMXBean();
    long gcCount = 0;
    long gcTime = 0;
    for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
      if (gc.getCollectionCount() >= 0) gcCount += gc.getCollectionCount();
      if (gc.getCollectionTime() >= 0) gcTime += gc.getCollectionTime();
    }
    String csv = "sampled_at,sample_point,heap_used_bytes,heap_committed_bytes,heap_max_bytes,live_threads,peak_threads,gc_collection_count,gc_collection_time_millis\n"
      + Instant.now() + ",POST_RUN_REPORT_GENERATION," + heap.getUsed() + ','
      + heap.getCommitted() + ',' + (heap.getMax() < 0 ? "" : heap.getMax()) + ','
      + threads.getThreadCount() + ',' + threads.getPeakThreadCount() + ',' + gcCount + ',' + gcTime + '\n';
    Files.writeString(path, csv, StandardCharsets.UTF_8);
  }

  private static long number(String source, String name, long fallback) {
    Matcher matcher = Pattern.compile(String.format(FIELD.pattern(), Pattern.quote(name))).matcher(source);
    return matcher.find() ? Long.parseLong(matcher.group(1).split("\\.")[0]) : fallback;
  }

  private static String decimal(String source, String name) {
    Matcher matcher = Pattern.compile(String.format(FIELD.pattern(), Pattern.quote(name))).matcher(source);
    return matcher.find() ? matcher.group(1) : "";
  }

  private static boolean balancedJson(String value) {
    int braces = 0;
    int brackets = 0;
    boolean quoted = false;
    boolean escaped = false;
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (quoted) {
        if (escaped) escaped = false;
        else if (c == '\\') escaped = true;
        else if (c == '"') quoted = false;
      } else if (c == '"') quoted = true;
      else if (c == '{') braces++;
      else if (c == '}') braces--;
      else if (c == '[') brackets++;
      else if (c == ']') brackets--;
      if (braces < 0 || brackets < 0) return false;
    }
    return !quoted && braces == 0 && brackets == 0;
  }

  private static String csv(String value) { return "\"" + value.replace("\"", "\"\"") + "\""; }
  private static String jsonStrings(List<String> values) {
    return values.stream().map(value -> "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
      .collect(java.util.stream.Collectors.joining(", ", "[", "]"));
  }
}
