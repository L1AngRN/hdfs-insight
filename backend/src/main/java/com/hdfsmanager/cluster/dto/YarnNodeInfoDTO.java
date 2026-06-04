package com.hdfsmanager.cluster.dto;

import java.time.Instant;

public class YarnNodeInfoDTO {

    private final String id;
    private final String hostName;
    private final String httpAddress;
    private final String state;
    private final String rack;
    private final long usedMemoryMb;
    private final long availableMemoryMb;
    private final int containerCount;
    private final String healthReport;
    private final Instant lastHealthUpdate;

    public YarnNodeInfoDTO(String id, String hostName, String httpAddress, String state, String rack,
                           long usedMemoryMb, long availableMemoryMb, int containerCount, String healthReport,
                           Instant lastHealthUpdate) {
        this.id = id;
        this.hostName = hostName;
        this.httpAddress = httpAddress;
        this.state = state;
        this.rack = rack;
        this.usedMemoryMb = usedMemoryMb;
        this.availableMemoryMb = availableMemoryMb;
        this.containerCount = containerCount;
        this.healthReport = healthReport;
        this.lastHealthUpdate = lastHealthUpdate;
    }

    public String getId() { return id; }
    public String getHostName() { return hostName; }
    public String getHttpAddress() { return httpAddress; }
    public String getState() { return state; }
    public String getRack() { return rack; }
    public long getUsedMemoryMb() { return usedMemoryMb; }
    public long getAvailableMemoryMb() { return availableMemoryMb; }
    public int getContainerCount() { return containerCount; }
    public String getHealthReport() { return healthReport; }
    public Instant getLastHealthUpdate() { return lastHealthUpdate; }
}
