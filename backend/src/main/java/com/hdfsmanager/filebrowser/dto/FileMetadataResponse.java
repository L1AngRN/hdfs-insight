package com.hdfsmanager.filebrowser.dto;

import java.time.Instant;

public class FileMetadataResponse {

    private final String name;
    private final String path;
    private final HdfsFileType type;
    private final Long sizeBytes;
    private final String permission;
    private final String owner;
    private final String group;
    private final Short replication;
    private final Long blockSize;
    private final Instant modificationTime;
    private final Instant accessTime;

    public FileMetadataResponse(String name, String path, HdfsFileType type, Long sizeBytes, String permission,
                                String owner, String group, Short replication, Long blockSize,
                                Instant modificationTime, Instant accessTime) {
        this.name = name;
        this.path = path;
        this.type = type;
        this.sizeBytes = sizeBytes;
        this.permission = permission;
        this.owner = owner;
        this.group = group;
        this.replication = replication;
        this.blockSize = blockSize;
        this.modificationTime = modificationTime;
        this.accessTime = accessTime;
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }

    public HdfsFileType getType() {
        return type;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    public String getPermission() {
        return permission;
    }

    public String getOwner() {
        return owner;
    }

    public String getGroup() {
        return group;
    }

    public Short getReplication() {
        return replication;
    }

    public Long getBlockSize() {
        return blockSize;
    }

    public Instant getModificationTime() {
        return modificationTime;
    }

    public Instant getAccessTime() {
        return accessTime;
    }
}
