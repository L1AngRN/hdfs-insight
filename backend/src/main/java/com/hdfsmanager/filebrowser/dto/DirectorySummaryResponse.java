package com.hdfsmanager.filebrowser.dto;

public class DirectorySummaryResponse {

    private final String path;
    private final long totalSizeBytes;
    private final long fileCount;
    private final long directoryCount;
    private final long quota;
    private final long spaceConsumedBytes;
    private final long spaceQuota;

    public DirectorySummaryResponse(String path, long totalSizeBytes, long fileCount, long directoryCount,
                                    long quota, long spaceConsumedBytes, long spaceQuota) {
        this.path = path;
        this.totalSizeBytes = totalSizeBytes;
        this.fileCount = fileCount;
        this.directoryCount = directoryCount;
        this.quota = quota;
        this.spaceConsumedBytes = spaceConsumedBytes;
        this.spaceQuota = spaceQuota;
    }

    public String getPath() {
        return path;
    }

    public long getTotalSizeBytes() {
        return totalSizeBytes;
    }

    public long getFileCount() {
        return fileCount;
    }

    public long getDirectoryCount() {
        return directoryCount;
    }

    public long getQuota() {
        return quota;
    }

    public long getSpaceConsumedBytes() {
        return spaceConsumedBytes;
    }

    public long getSpaceQuota() {
        return spaceQuota;
    }
}
