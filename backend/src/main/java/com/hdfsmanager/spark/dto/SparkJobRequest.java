package com.hdfsmanager.spark.dto;

public class SparkJobRequest {

    private String inputPath;
    private String outputPath;
    private Boolean writeToHBase;
    private Integer bucketMinutes;
    private Long maxBytes;
    private Boolean internal;

    public String getInputPath() {
        return inputPath;
    }

    public void setInputPath(String inputPath) {
        this.inputPath = inputPath;
    }

    public String getOutputPath() {
        return outputPath;
    }

    public void setOutputPath(String outputPath) {
        this.outputPath = outputPath;
    }

    public Boolean getWriteToHBase() {
        return writeToHBase;
    }

    public void setWriteToHBase(Boolean writeToHBase) {
        this.writeToHBase = writeToHBase;
    }

    public Integer getBucketMinutes() {
        return bucketMinutes;
    }

    public void setBucketMinutes(Integer bucketMinutes) {
        this.bucketMinutes = bucketMinutes;
    }

    public Long getMaxBytes() {
        return maxBytes;
    }

    public void setMaxBytes(Long maxBytes) {
        this.maxBytes = maxBytes;
    }

    public Boolean getInternal() {
        return internal;
    }

    public void setInternal(Boolean internal) {
        this.internal = internal;
    }
}
