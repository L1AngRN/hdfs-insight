package com.hdfsmanager.spark.dto;

public class SparkJobRequest {

    private String inputPath;
    private String outputPath;
    private Boolean writeToHBase;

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
}
