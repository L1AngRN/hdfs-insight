package com.hdfsmanager.metadata.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class DirectoryAnalysisSnapshot {

    private final String path;
    private final long scannedFileCount;
    private final long totalBlockCount;
    private final long totalBlockInstanceCount;
    private final boolean truncated;
    private final Map<String, Long> fileTypeStats;
    private final Map<String, Long> fileSizeBucketStats;
    private final List<DataNodeBlockStat> dataNodeBlockStats;
    private final Instant capturedAt;

    public DirectoryAnalysisSnapshot(String path, long scannedFileCount, long totalBlockCount,
                                     long totalBlockInstanceCount, boolean truncated,
                                     Map<String, Long> fileTypeStats, Map<String, Long> fileSizeBucketStats,
                                     List<DataNodeBlockStat> dataNodeBlockStats, Instant capturedAt) {
        this.path = path;
        this.scannedFileCount = scannedFileCount;
        this.totalBlockCount = totalBlockCount;
        this.totalBlockInstanceCount = totalBlockInstanceCount;
        this.truncated = truncated;
        this.fileTypeStats = fileTypeStats;
        this.fileSizeBucketStats = fileSizeBucketStats;
        this.dataNodeBlockStats = dataNodeBlockStats;
        this.capturedAt = capturedAt;
    }

    public String getPath() { return path; }
    public long getScannedFileCount() { return scannedFileCount; }
    public long getTotalBlockCount() { return totalBlockCount; }
    public long getTotalBlockInstanceCount() { return totalBlockInstanceCount; }
    public boolean isTruncated() { return truncated; }
    public Map<String, Long> getFileTypeStats() { return fileTypeStats; }
    public Map<String, Long> getFileSizeBucketStats() { return fileSizeBucketStats; }
    public List<DataNodeBlockStat> getDataNodeBlockStats() { return dataNodeBlockStats; }
    public Instant getCapturedAt() { return capturedAt; }

    public static class DataNodeBlockStat {
        private final String node;
        private final long blockInstanceCount;

        public DataNodeBlockStat(String node, long blockInstanceCount) {
            this.node = node;
            this.blockInstanceCount = blockInstanceCount;
        }

        public String getNode() { return node; }
        public long getBlockInstanceCount() { return blockInstanceCount; }
    }
}
