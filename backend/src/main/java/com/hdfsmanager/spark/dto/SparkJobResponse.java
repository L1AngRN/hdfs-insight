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
    private final long elapsedMs;
    private final Instant lastUpdatedAt;
    private final Instant lastLogAt;
    private final String stdoutTail;
    private final String stderrTail;
    private final String errorMessage;
    private final String diagnosticMessage;
    private final String yarnState;
    private final String yarnFinalStatus;
    private final String trackingUrl;
    private final boolean internal;

    public SparkJobResponse(String jobId, String yarnAppId, SparkJobStatus status, String inputPath,
                            String outputPath, Instant submittedAt, Instant startedAt, Instant finishedAt,
                            long durationMs, String stdoutTail, String stderrTail, String errorMessage) {
        this(jobId, yarnAppId, status, inputPath, outputPath, submittedAt, startedAt, finishedAt, durationMs,
                durationMs, finishedAt != null ? finishedAt : startedAt, null, stdoutTail, stderrTail, errorMessage,
                null, null, null, null, false);
    }

    public SparkJobResponse(String jobId, String yarnAppId, SparkJobStatus status, String inputPath,
                            String outputPath, Instant submittedAt, Instant startedAt, Instant finishedAt,
                            long durationMs, long elapsedMs, Instant lastUpdatedAt, Instant lastLogAt,
                            String stdoutTail, String stderrTail, String errorMessage, String diagnosticMessage,
                            String yarnState, String yarnFinalStatus, String trackingUrl) {
        this(jobId, yarnAppId, status, inputPath, outputPath, submittedAt, startedAt, finishedAt, durationMs,
                elapsedMs, lastUpdatedAt, lastLogAt, stdoutTail, stderrTail, errorMessage, diagnosticMessage,
                yarnState, yarnFinalStatus, trackingUrl, false);
    }

    public SparkJobResponse(String jobId, String yarnAppId, SparkJobStatus status, String inputPath,
                            String outputPath, Instant submittedAt, Instant startedAt, Instant finishedAt,
                            long durationMs, long elapsedMs, Instant lastUpdatedAt, Instant lastLogAt,
                            String stdoutTail, String stderrTail, String errorMessage, String diagnosticMessage,
                            String yarnState, String yarnFinalStatus, String trackingUrl, boolean internal) {
        this.jobId = jobId;
        this.yarnAppId = yarnAppId;
        this.status = status;
        this.inputPath = inputPath;
        this.outputPath = outputPath;
        this.submittedAt = submittedAt;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.durationMs = durationMs;
        this.elapsedMs = elapsedMs;
        this.lastUpdatedAt = lastUpdatedAt;
        this.lastLogAt = lastLogAt;
        this.stdoutTail = stdoutTail;
        this.stderrTail = stderrTail;
        this.errorMessage = errorMessage;
        this.diagnosticMessage = diagnosticMessage;
        this.yarnState = yarnState;
        this.yarnFinalStatus = yarnFinalStatus;
        this.trackingUrl = trackingUrl;
        this.internal = internal;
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
    public long getElapsedMs() { return elapsedMs; }
    public Instant getLastUpdatedAt() { return lastUpdatedAt; }
    public Instant getLastLogAt() { return lastLogAt; }
    public String getStdoutTail() { return stdoutTail; }
    public String getStderrTail() { return stderrTail; }
    public String getErrorMessage() { return errorMessage; }
    public String getDiagnosticMessage() { return diagnosticMessage; }
    public String getYarnState() { return yarnState; }
    public String getYarnFinalStatus() { return yarnFinalStatus; }
    public String getTrackingUrl() { return trackingUrl; }
    public boolean isInternal() { return internal; }
}
