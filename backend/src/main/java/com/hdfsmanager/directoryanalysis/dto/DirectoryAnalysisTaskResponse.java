package com.hdfsmanager.directoryanalysis.dto;

import java.time.Instant;
import java.util.List;

public class DirectoryAnalysisTaskResponse {

    private final String taskId;
    private final String path;
    private final AnalysisTaskStatus status;
    private final long scannedFileCount;
    private final int scanLimit;
    private final boolean truncated;
    private final List<CountStatResponse> fileTypeStats;
    private final List<CountStatResponse> fileSizeBucketStats;
    private final long totalBlockCount;
    private final long totalBlockInstanceCount;
    private final List<DataNodeBlockStatResponse> dataNodeBlockStats;
    private final Instant startedAt;
    private final Instant finishedAt;
    private final String errorMessage;

    public DirectoryAnalysisTaskResponse(String taskId, String path, AnalysisTaskStatus status, long scannedFileCount,
                                         int scanLimit, boolean truncated, List<CountStatResponse> fileTypeStats,
                                         List<CountStatResponse> fileSizeBucketStats, long totalBlockCount,
                                         long totalBlockInstanceCount,
                                         List<DataNodeBlockStatResponse> dataNodeBlockStats, Instant startedAt,
                                         Instant finishedAt, String errorMessage) {
        this.taskId = taskId;
        this.path = path;
        this.status = status;
        this.scannedFileCount = scannedFileCount;
        this.scanLimit = scanLimit;
        this.truncated = truncated;
        this.fileTypeStats = fileTypeStats;
        this.fileSizeBucketStats = fileSizeBucketStats;
        this.totalBlockCount = totalBlockCount;
        this.totalBlockInstanceCount = totalBlockInstanceCount;
        this.dataNodeBlockStats = dataNodeBlockStats;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.errorMessage = errorMessage;
    }

    public String getTaskId() { return taskId; }
    public String getPath() { return path; }
    public AnalysisTaskStatus getStatus() { return status; }
    public long getScannedFileCount() { return scannedFileCount; }
    public int getScanLimit() { return scanLimit; }
    public boolean isTruncated() { return truncated; }
    public List<CountStatResponse> getFileTypeStats() { return fileTypeStats; }
    public List<CountStatResponse> getFileSizeBucketStats() { return fileSizeBucketStats; }
    public long getTotalBlockCount() { return totalBlockCount; }
    public long getTotalBlockInstanceCount() { return totalBlockInstanceCount; }
    public List<DataNodeBlockStatResponse> getDataNodeBlockStats() { return dataNodeBlockStats; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public String getErrorMessage() { return errorMessage; }
}
