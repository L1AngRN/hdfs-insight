package com.hdfsmanager.metadata.dto;

import java.time.Instant;
import java.util.Map;

public class LogLevelSnapshot {

    private final String path;
    private final String jobId;
    private final String source;
    private final long fileSizeBytes;
    private final long analyzedBytes;
    private final Map<String, Long> levelCounts;
    private final long durationMs;
    private final Instant capturedAt;
    private final Integer bucketMinutes;
    private final String timestampZone;
    private final Object timeSeries;
    private final Object parseStats;

    public LogLevelSnapshot(String path, String source, long fileSizeBytes, long analyzedBytes,
                            Map<String, Long> levelCounts, long durationMs, Instant capturedAt) {
        this(path, null, source, fileSizeBytes, analyzedBytes, levelCounts, durationMs, capturedAt,
                null, null, null, null);
    }

    public LogLevelSnapshot(String path, String jobId, String source, long fileSizeBytes, long analyzedBytes,
                            Map<String, Long> levelCounts, long durationMs, Instant capturedAt,
                            Integer bucketMinutes, String timestampZone, Object timeSeries, Object parseStats) {
        this.path = path;
        this.jobId = jobId;
        this.source = source;
        this.fileSizeBytes = fileSizeBytes;
        this.analyzedBytes = analyzedBytes;
        this.levelCounts = levelCounts;
        this.durationMs = durationMs;
        this.capturedAt = capturedAt;
        this.bucketMinutes = bucketMinutes;
        this.timestampZone = timestampZone;
        this.timeSeries = timeSeries;
        this.parseStats = parseStats;
    }

    public String getPath() { return path; }
    public String getJobId() { return jobId; }
    public String getSource() { return source; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public long getAnalyzedBytes() { return analyzedBytes; }
    public Map<String, Long> getLevelCounts() { return levelCounts; }
    public long getDurationMs() { return durationMs; }
    public Instant getCapturedAt() { return capturedAt; }
    public Integer getBucketMinutes() { return bucketMinutes; }
    public String getTimestampZone() { return timestampZone; }
    public Object getTimeSeries() { return timeSeries; }
    public Object getParseStats() { return parseStats; }
}
