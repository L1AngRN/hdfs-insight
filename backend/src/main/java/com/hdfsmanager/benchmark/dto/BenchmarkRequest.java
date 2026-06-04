package com.hdfsmanager.benchmark.dto;

public class BenchmarkRequest {

    private String inputPath;
    private Long maxBytes;
    private Boolean runSpark;

    public String getInputPath() {
        return inputPath;
    }

    public void setInputPath(String inputPath) {
        this.inputPath = inputPath;
    }

    public Long getMaxBytes() {
        return maxBytes;
    }

    public void setMaxBytes(Long maxBytes) {
        this.maxBytes = maxBytes;
    }

    public Boolean getRunSpark() {
        return runSpark;
    }

    public void setRunSpark(Boolean runSpark) {
        this.runSpark = runSpark;
    }
}
