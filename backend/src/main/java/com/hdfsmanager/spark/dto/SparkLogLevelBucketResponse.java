package com.hdfsmanager.spark.dto;

import java.time.Instant;
import java.util.Map;

public class SparkLogLevelBucketResponse {

    private Instant bucketStart;
    private Map<String, Long> levelCounts;

    public Instant getBucketStart() {
        return bucketStart;
    }

    public void setBucketStart(Instant bucketStart) {
        this.bucketStart = bucketStart;
    }

    public Map<String, Long> getLevelCounts() {
        return levelCounts;
    }

    public void setLevelCounts(Map<String, Long> levelCounts) {
        this.levelCounts = levelCounts;
    }
}
