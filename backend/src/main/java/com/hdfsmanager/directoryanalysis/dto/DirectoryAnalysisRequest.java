package com.hdfsmanager.directoryanalysis.dto;

public class DirectoryAnalysisRequest {

    private String path;
    private Integer maxFiles;
    private Boolean includeBlockStats;
    private Boolean includeFileTypeStats;
    private Boolean includeSizeBucketStats;

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public Integer getMaxFiles() {
        return maxFiles;
    }

    public void setMaxFiles(Integer maxFiles) {
        this.maxFiles = maxFiles;
    }

    public Boolean getIncludeBlockStats() {
        return includeBlockStats;
    }

    public void setIncludeBlockStats(Boolean includeBlockStats) {
        this.includeBlockStats = includeBlockStats;
    }

    public Boolean getIncludeFileTypeStats() {
        return includeFileTypeStats;
    }

    public void setIncludeFileTypeStats(Boolean includeFileTypeStats) {
        this.includeFileTypeStats = includeFileTypeStats;
    }

    public Boolean getIncludeSizeBucketStats() {
        return includeSizeBucketStats;
    }

    public void setIncludeSizeBucketStats(Boolean includeSizeBucketStats) {
        this.includeSizeBucketStats = includeSizeBucketStats;
    }
}
