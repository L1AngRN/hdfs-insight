package com.hdfsmanager.spark.dto;

import java.time.Instant;

public class SparkJobResponse {

    private final String jobId;
    private final String yarnAppId;
    private final SparkJobStatus status;
    private final String inputPath;
    private final String outputPath;
    private final Instant submittedAt;
    private final Instant startedAt;
    private final Instant finishedAt;
    private final long durationMs;
    private final String stdoutTail;
    private final String stderrTail;
    private final String errorMessage;

    public SparkJobResponse(String jobId, String yarnAppId, SparkJobStatus status, String inputPath,
                            String outputPath, Instant submittedAt, Instant startedAt, Instant finishedAt,
                            long durationMs, String stdoutTail, String stderrTail, String errorMessage) {
        this.jobId = jobId;
        this.yarnAppId = yarnAppId;
        this.status = status;
        this.inputPath = inputPath;
        this.outputPath = outputPath;
        this.submittedAt = submittedAt;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.durationMs = durationMs;
        this.stdoutTail = stdoutTail;
        this.stderrTail = stderrTail;
        this.errorMessage = errorMessage;
    }

    public String getJobId() { return jobId; }
    public String getYarnAppId() { return yarnAppId; }
    public SparkJobStatus getStatus() { return status; }
    public String getInputPath() { return inputPath; }
    public String getOutputPath() { return outputPath; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public long getDurationMs() { return durationMs; }
    public String getStdoutTail() { return stdoutTail; }
    public String getStderrTail() { return stderrTail; }
    public String getErrorMessage() { return errorMessage; }
}
