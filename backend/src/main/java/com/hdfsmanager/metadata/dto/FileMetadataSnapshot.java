package com.hdfsmanager.metadata.dto;

import java.time.Instant;
import java.util.List;

public class FileMetadataSnapshot {

    private final String path;
    private final long sizeBytes;
    private final short replication;
    private final long blockSize;
    private final String owner;
    private final String group;
    private final String permission;
    private final Instant modificationTime;
    private final long blockCount;
    private final long blockInstanceCount;
    private final List<String> blockHosts;
    private final Instant capturedAt;

    public FileMetadataSnapshot(String path, long sizeBytes, short replication, long blockSize, String owner,
                                String group, String permission, Instant modificationTime, long blockCount,
                                long blockInstanceCount, List<String> blockHosts, Instant capturedAt) {
        this.path = path;
        this.sizeBytes = sizeBytes;
        this.replication = replication;
        this.blockSize = blockSize;
        this.owner = owner;
        this.group = group;
        this.permission = permission;
        this.modificationTime = modificationTime;
        this.blockCount = blockCount;
        this.blockInstanceCount = blockInstanceCount;
        this.blockHosts = blockHosts;
        this.capturedAt = capturedAt;
    }

    public String getPath() { return path; }
    public long getSizeBytes() { return sizeBytes; }
    public short getReplication() { return replication; }
    public long getBlockSize() { return blockSize; }
    public String getOwner() { return owner; }
    public String getGroup() { return group; }
    public String getPermission() { return permission; }
    public Instant getModificationTime() { return modificationTime; }
    public long getBlockCount() { return blockCount; }
    public long getBlockInstanceCount() { return blockInstanceCount; }
    public List<String> getBlockHosts() { return blockHosts; }
    public Instant getCapturedAt() { return capturedAt; }
}
