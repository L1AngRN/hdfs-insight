package com.hdfsmanager.benchmark.dto;

import java.time.Instant;
import java.util.Map;

public class BenchmarkResponse {

    private final String benchmarkId;
    private final String status;
    private final String inputPath;
    private final long fileSizeBytes;
    private final long analyzedBytes;
    private final SingleMachineResult singleMachine;
    private final DistributedResult distributed;
    private final Double speedup;
    private final Instant capturedAt;

    public BenchmarkResponse(String inputPath, long fileSizeBytes, long analyzedBytes,
                             SingleMachineResult singleMachine, DistributedResult distributed,
                             Double speedup, Instant capturedAt) {
        this(null, null, inputPath, fileSizeBytes, analyzedBytes, singleMachine, distributed, speedup, capturedAt);
    }

    public BenchmarkResponse(String benchmarkId, String status, String inputPath, long fileSizeBytes, long analyzedBytes,
                             SingleMachineResult singleMachine, DistributedResult distributed,
                             Double speedup, Instant capturedAt) {
        this.benchmarkId = benchmarkId;
        this.status = status;
        this.inputPath = inputPath;
        this.fileSizeBytes = fileSizeBytes;
        this.analyzedBytes = analyzedBytes;
        this.singleMachine = singleMachine;
        this.distributed = distributed;
        this.speedup = speedup;
        this.capturedAt = capturedAt;
    }

    public String getBenchmarkId() { return benchmarkId; }
    public String getStatus() { return status; }
    public String getInputPath() { return inputPath; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public long getAnalyzedBytes() { return analyzedBytes; }
    public SingleMachineResult getSingleMachine() { return singleMachine; }
    public DistributedResult getDistributed() { return distributed; }
    public Double getSpeedup() { return speedup; }
    public Instant getCapturedAt() { return capturedAt; }

    public static class SingleMachineResult {
        private final long durationMs;
        private final long lineCount;
        private final Map<String, Long> levelCounts;
        private final String errorMessage;

        public SingleMachineResult(long durationMs, long lineCount, Map<String, Long> levelCounts,
                                   String errorMessage) {
            this.durationMs = durationMs;
            this.lineCount = lineCount;
            this.levelCounts = levelCounts;
            this.errorMessage = errorMessage;
        }

        public long getDurationMs() { return durationMs; }
        public long getLineCount() { return lineCount; }
        public Map<String, Long> getLevelCounts() { return levelCounts; }
        public String getErrorMessage() { return errorMessage; }
    }

    public static class DistributedResult {
        private final String jobId;
        private final String yarnAppId;
        private final String outputPath;
        private final long durationMs;
        private final String status;
        private final String errorMessage;

        public DistributedResult(String jobId, String yarnAppId, String outputPath, long durationMs, String status,
                                 String errorMessage) {
            this.jobId = jobId;
            this.yarnAppId = yarnAppId;
            this.outputPath = outputPath;
            this.durationMs = durationMs;
            this.status = status;
            this.errorMessage = errorMessage;
        }

        public String getJobId() { return jobId; }
        public String getYarnAppId() { return yarnAppId; }
        public String getOutputPath() { return outputPath; }
        public long getDurationMs() { return durationMs; }
        public String getStatus() { return status; }
        public String getErrorMessage() { return errorMessage; }
    }
}
