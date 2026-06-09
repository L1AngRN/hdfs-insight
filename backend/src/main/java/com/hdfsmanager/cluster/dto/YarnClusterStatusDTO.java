package com.hdfsmanager.cluster.dto;

import java.time.Instant;
import java.util.List;

public class YarnClusterStatusDTO {

    private final String resourceManagerUrl;
    private final int totalNodeManagerCount;
    private final int runningNodeManagerCount;
    private final int unhealthyNodeManagerCount;
    private final List<YarnNodeInfoDTO> nodes;
    private final Instant collectedAt;

    public YarnClusterStatusDTO(String resourceManagerUrl, int totalNodeManagerCount, int runningNodeManagerCount,
                                int unhealthyNodeManagerCount, List<YarnNodeInfoDTO> nodes, Instant collectedAt) {
        this.resourceManagerUrl = resourceManagerUrl;
        this.totalNodeManagerCount = totalNodeManagerCount;
        this.runningNodeManagerCount = runningNodeManagerCount;
        this.unhealthyNodeManagerCount = unhealthyNodeManagerCount;
        this.nodes = nodes;
        this.collectedAt = collectedAt;
    }

    public String getResourceManagerUrl() { return resourceManagerUrl; }
    public int getTotalNodeManagerCount() { return totalNodeManagerCount; }
    public int getRunningNodeManagerCount() { return runningNodeManagerCount; }
    public int getUnhealthyNodeManagerCount() { return unhealthyNodeManagerCount; }
    public List<YarnNodeInfoDTO> getNodes() { return nodes; }
    public Instant getCollectedAt() { return collectedAt; }
}
