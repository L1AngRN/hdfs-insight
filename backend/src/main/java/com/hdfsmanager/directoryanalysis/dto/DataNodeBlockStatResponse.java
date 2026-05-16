package com.hdfsmanager.directoryanalysis.dto;

public class DataNodeBlockStatResponse {

    private final String node;
    private final long blockInstanceCount;

    public DataNodeBlockStatResponse(String node, long blockInstanceCount) {
        this.node = node;
        this.blockInstanceCount = blockInstanceCount;
    }

    public String getNode() {
        return node;
    }

    public long getBlockInstanceCount() {
        return blockInstanceCount;
    }
}
