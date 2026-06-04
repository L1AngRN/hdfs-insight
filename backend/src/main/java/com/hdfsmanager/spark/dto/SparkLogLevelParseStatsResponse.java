package com.hdfsmanager.spark.dto;

public class SparkLogLevelParseStatsResponse {

    private long totalLines;
    private long timestampMatchedLines;
    private long timestampUnmatchedLines;

    public long getTotalLines() {
        return totalLines;
    }

    public void setTotalLines(long totalLines) {
        this.totalLines = totalLines;
    }

    public long getTimestampMatchedLines() {
        return timestampMatchedLines;
    }

    public void setTimestampMatchedLines(long timestampMatchedLines) {
        this.timestampMatchedLines = timestampMatchedLines;
    }

    public long getTimestampUnmatchedLines() {
        return timestampUnmatchedLines;
    }

    public void setTimestampUnmatchedLines(long timestampUnmatchedLines) {
        this.timestampUnmatchedLines = timestampUnmatchedLines;
    }
}
