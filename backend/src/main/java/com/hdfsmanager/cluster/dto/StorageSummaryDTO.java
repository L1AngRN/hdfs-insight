package com.hdfsmanager.cluster.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "HDFS storage capacity summary")
public class StorageSummaryDTO {

    @Schema(description = "Total storage capacity in bytes", example = "214748364800")
    private final long capacityBytes;

    @Schema(description = "Used storage in bytes", example = "10737418240")
    private final long usedBytes;

    @Schema(description = "Remaining storage in bytes", example = "203581449216")
    private final long remainingBytes;

    @Schema(description = "Used storage percentage", example = "5.0")
    private final double usedPercent;

    public StorageSummaryDTO(long capacityBytes, long usedBytes, long remainingBytes, double usedPercent) {
        this.capacityBytes = capacityBytes;
        this.usedBytes = usedBytes;
        this.remainingBytes = remainingBytes;
        this.usedPercent = usedPercent;
    }

    public long getCapacityBytes() {
        return capacityBytes;
    }

    public long getUsedBytes() {
        return usedBytes;
    }

    public long getRemainingBytes() {
        return remainingBytes;
    }

    public double getUsedPercent() {
        return usedPercent;
    }
}
