package com.hdfsmanager.loganalysis.dto;

import java.util.List;

public class LogLevelAnalysisResponse {

    private final String path;
    private final long fileSizeBytes;
    private final String sampleMode;
    private final long sampleStartOffset;
    private final long analyzedBytes;
    private final long maxBytes;
    private final List<LogLevelStatResponse> levels;
    private final boolean formatMatched;

    public LogLevelAnalysisResponse(String path, long fileSizeBytes, String sampleMode, long sampleStartOffset,
                                    long analyzedBytes, long maxBytes, List<LogLevelStatResponse> levels,
                                    boolean formatMatched) {
        this.path = path;
        this.fileSizeBytes = fileSizeBytes;
        this.sampleMode = sampleMode;
        this.sampleStartOffset = sampleStartOffset;
        this.analyzedBytes = analyzedBytes;
        this.maxBytes = maxBytes;
        this.levels = levels;
        this.formatMatched = formatMatched;
    }

    public String getPath() { return path; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public String getSampleMode() { return sampleMode; }
    public long getSampleStartOffset() { return sampleStartOffset; }
    public long getAnalyzedBytes() { return analyzedBytes; }
    public long getMaxBytes() { return maxBytes; }
    public List<LogLevelStatResponse> getLevels() { return levels; }
    public boolean isFormatMatched() { return formatMatched; }
}
