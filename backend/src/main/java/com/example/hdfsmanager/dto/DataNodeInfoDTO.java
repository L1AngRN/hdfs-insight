package com.example.hdfsmanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "HDFS DataNode status information")
public class DataNodeInfoDTO {

    private final String name;
    private final String hostName;
    private final String networkLocation;
    private final String status;
    private final long capacityBytes;
    private final long dfsUsedBytes;
    private final long nonDfsUsedBytes;
    private final long remainingBytes;
    private final double usedPercent;
    private final int xceiverCount;
    private final Instant lastUpdate;

    public DataNodeInfoDTO(String name, String hostName, String networkLocation, String status,
                           long capacityBytes, long dfsUsedBytes, long nonDfsUsedBytes,
                           long remainingBytes, double usedPercent, int xceiverCount, Instant lastUpdate) {
        this.name = name;
        this.hostName = hostName;
        this.networkLocation = networkLocation;
        this.status = status;
        this.capacityBytes = capacityBytes;
        this.dfsUsedBytes = dfsUsedBytes;
        this.nonDfsUsedBytes = nonDfsUsedBytes;
        this.remainingBytes = remainingBytes;
        this.usedPercent = usedPercent;
        this.xceiverCount = xceiverCount;
        this.lastUpdate = lastUpdate;
    }

    public String getName() {
        return name;
    }

    public String getHostName() {
        return hostName;
    }

    public String getNetworkLocation() {
        return networkLocation;
    }

    public String getStatus() {
        return status;
    }

    public long getCapacityBytes() {
        return capacityBytes;
    }

    public long getDfsUsedBytes() {
        return dfsUsedBytes;
    }

    public long getNonDfsUsedBytes() {
        return nonDfsUsedBytes;
    }

    public long getRemainingBytes() {
        return remainingBytes;
    }

    public double getUsedPercent() {
        return usedPercent;
    }

    public int getXceiverCount() {
        return xceiverCount;
    }

    public Instant getLastUpdate() {
        return lastUpdate;
    }
}
