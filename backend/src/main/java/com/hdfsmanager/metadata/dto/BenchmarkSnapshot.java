package com.hdfsmanager.metadata.dto;

import java.time.Instant;
import java.util.Map;

public class BenchmarkSnapshot {

    private final String benchmarkId;
    private final String inputPath;
    private final String outputPath;
    private final String status;
    private final long fileSizeBytes;
    private final long analyzedBytes;
    private final long singleMachineDurationMs;
    private final long singleMachineLineCount;
    private final Map<String, Long> singleMachineLevelCounts;
    private final String singleMachineErrorMessage;
    private final String sparkJobId;
    private final String sparkYarnAppId;
    private final long sparkDurationMs;
    private final String sparkStatus;
    private final String sparkErrorMessage;
    private final Double speedup;
    private final Instant capturedAt;

    public BenchmarkSnapshot(String benchmarkId, String inputPath, String outputPath, String status,
                             long fileSizeBytes, long analyzedBytes, long singleMachineDurationMs,
                             long singleMachineLineCount, Map<String, Long> singleMachineLevelCounts,
                             String singleMachineErrorMessage, String sparkJobId, String sparkYarnAppId,
                             long sparkDurationMs, String sparkStatus, String sparkErrorMessage,
                             Double speedup, Instant capturedAt) {
        this.benchmarkId = benchmarkId;
        this.inputPath = inputPath;
        this.outputPath = outputPath;
        this.status = status;
        this.fileSizeBytes = fileSizeBytes;
        this.analyzedBytes = analyzedBytes;
        this.singleMachineDurationMs = singleMachineDurationMs;
        this.singleMachineLineCount = singleMachineLineCount;
        this.singleMachineLevelCounts = singleMachineLevelCounts;
        this.singleMachineErrorMessage = singleMachineErrorMessage;
        this.sparkJobId = sparkJobId;
        this.sparkYarnAppId = sparkYarnAppId;
        this.sparkDurationMs = sparkDurationMs;
        this.sparkStatus = sparkStatus;
        this.sparkErrorMessage = sparkErrorMessage;
        this.speedup = speedup;
        this.capturedAt = capturedAt;
    }

    public String getBenchmarkId() { return benchmarkId; }
    public String getInputPath() { return inputPath; }
    public String getOutputPath() { return outputPath; }
    public String getStatus() { return status; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public long getAnalyzedBytes() { return analyzedBytes; }
    public long getSingleMachineDurationMs() { return singleMachineDurationMs; }
    public long getSingleMachineLineCount() { return singleMachineLineCount; }
    public Map<String, Long> getSingleMachineLevelCounts() { return singleMachineLevelCounts; }
    public String getSingleMachineErrorMessage() { return singleMachineErrorMessage; }
    public String getSparkJobId() { return sparkJobId; }
    public String getSparkYarnAppId() { return sparkYarnAppId; }
    public long getSparkDurationMs() { return sparkDurationMs; }
    public String getSparkStatus() { return sparkStatus; }
    public String getSparkErrorMessage() { return sparkErrorMessage; }
    public Double getSpeedup() { return speedup; }
    public Instant getCapturedAt() { return capturedAt; }
}
