package com.hdfsmanager.blockanalysis.dto;

import java.util.List;

public class BlockLocationResponse {

    private final int index;
    private final long offset;
    private final long length;
    private final List<String> hosts;
    private final List<String> names;
    private final List<String> topologyPaths;

    public BlockLocationResponse(int index, long offset, long length, List<String> hosts,
                                 List<String> names, List<String> topologyPaths) {
        this.index = index;
        this.offset = offset;
        this.length = length;
        this.hosts = hosts;
        this.names = names;
        this.topologyPaths = topologyPaths;
    }

    public int getIndex() {
        return index;
    }

    public long getOffset() {
        return offset;
    }

    public long getLength() {
        return length;
    }

    public List<String> getHosts() {
        return hosts;
    }

    public List<String> getNames() {
        return names;
    }

    public List<String> getTopologyPaths() {
        return topologyPaths;
    }
}
