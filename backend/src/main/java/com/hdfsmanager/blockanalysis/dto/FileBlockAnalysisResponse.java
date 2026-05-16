package com.hdfsmanager.blockanalysis.dto;

import java.util.List;

public class FileBlockAnalysisResponse {

    private final String path;
    private final long fileSizeBytes;
    private final long blockSizeBytes;
    private final int blockCount;
    private final short replication;
    private final List<BlockLocationResponse> blocks;
    private final List<String> nodes;

    public FileBlockAnalysisResponse(String path, long fileSizeBytes, long blockSizeBytes, int blockCount,
                                     short replication, List<BlockLocationResponse> blocks, List<String> nodes) {
        this.path = path;
        this.fileSizeBytes = fileSizeBytes;
        this.blockSizeBytes = blockSizeBytes;
        this.blockCount = blockCount;
        this.replication = replication;
        this.blocks = blocks;
        this.nodes = nodes;
    }

    public String getPath() {
        return path;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public long getBlockSizeBytes() {
        return blockSizeBytes;
    }

    public int getBlockCount() {
        return blockCount;
    }

    public short getReplication() {
        return replication;
    }

    public List<BlockLocationResponse> getBlocks() {
        return blocks;
    }

    public List<String> getNodes() {
        return nodes;
    }
}
