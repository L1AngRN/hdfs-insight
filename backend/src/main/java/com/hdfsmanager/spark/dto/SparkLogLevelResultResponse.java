package com.hdfsmanager.spark.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public class SparkLogLevelResultResponse {

    private String path;
    private String source;
    private Map<String, Long> levelCounts;
    private int bucketMinutes;
    private String timestampZone;
    private List<SparkLogLevelBucketResponse> timeSeries;
    private SparkLogLevelParseStatsResponse parseStats;
    private long durationMs;
    private Instant capturedAt;

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Map<String, Long> getLevelCounts() {
        return levelCounts;
    }

    public void setLevelCounts(Map<String, Long> levelCounts) {
        this.levelCounts = levelCounts;
    }

    public int getBucketMinutes() {
        return bucketMinutes;
    }

    public void setBucketMinutes(int bucketMinutes) {
        this.bucketMinutes = bucketMinutes;
    }

    public String getTimestampZone() {
        return timestampZone;
    }

    public void setTimestampZone(String timestampZone) {
        this.timestampZone = timestampZone;
    }

    public List<SparkLogLevelBucketResponse> getTimeSeries() {
        return timeSeries;
    }

    public void setTimeSeries(List<SparkLogLevelBucketResponse> timeSeries) {
        this.timeSeries = timeSeries;
    }

    public SparkLogLevelParseStatsResponse getParseStats() {
        return parseStats;
    }

    public void setParseStats(SparkLogLevelParseStatsResponse parseStats) {
        this.parseStats = parseStats;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public Instant getCapturedAt() {
        return capturedAt;
    }

    public void setCapturedAt(Instant capturedAt) {
        this.capturedAt = capturedAt;
    }
}
