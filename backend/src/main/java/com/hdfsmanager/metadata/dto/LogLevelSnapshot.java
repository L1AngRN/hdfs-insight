package com.hdfsmanager.metadata.dto;

import java.time.Instant;
import java.util.Map;

public class LogLevelSnapshot {

    private final String path;
    private final String source;
    private final long fileSizeBytes;
    private final long analyzedBytes;
    private final Map<String, Long> levelCounts;
    private final long durationMs;
    private final Instant capturedAt;

    public LogLevelSnapshot(String path, String source, long fileSizeBytes, long analyzedBytes,
                            Map<String, Long> levelCounts, long durationMs, Instant capturedAt) {
        this.path = path;
        this.source = source;
        this.fileSizeBytes = fileSizeBytes;
        this.analyzedBytes = analyzedBytes;
        this.levelCounts = levelCounts;
        this.durationMs = durationMs;
        this.capturedAt = capturedAt;
    }

    public String getPath() { return path; }
    public String getSource() { return source; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public long getAnalyzedBytes() { return analyzedBytes; }
    public Map<String, Long> getLevelCounts() { return levelCounts; }
    public long getDurationMs() { return durationMs; }
    public Instant getCapturedAt() { return capturedAt; }
}
