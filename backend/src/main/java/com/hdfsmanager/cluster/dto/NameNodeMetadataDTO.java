package com.hdfsmanager.cluster.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "NameNode metadata overview")
public class NameNodeMetadataDTO {

    private final long fileCount;
    private final long directoryCount;
    private final long blockCount;
    private final long metadataObjectCount;
    private final int defaultReplication;
    private final long defaultBlockSizeBytes;

    public NameNodeMetadataDTO(long fileCount, long directoryCount, long blockCount,
                               long metadataObjectCount, int defaultReplication,
                               long defaultBlockSizeBytes) {
        this.fileCount = fileCount;
        this.directoryCount = directoryCount;
        this.blockCount = blockCount;
        this.metadataObjectCount = metadataObjectCount;
        this.defaultReplication = defaultReplication;
        this.defaultBlockSizeBytes = defaultBlockSizeBytes;
    }

    public long getFileCount() {
        return fileCount;
    }

    public long getDirectoryCount() {
        return directoryCount;
    }

    public long getBlockCount() {
        return blockCount;
    }

    public long getMetadataObjectCount() {
        return metadataObjectCount;
    }

    public int getDefaultReplication() {
        return defaultReplication;
    }

    public long getDefaultBlockSizeBytes() {
        return defaultBlockSizeBytes;
    }
}
