package com.hdfsmanager.cluster.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "HDFS cluster status response")
public class HdfsClusterStatusDTO {

    private final String defaultFs;
    private final String user;
    private final String nameNodeUri;
    private final StorageSummaryDTO storage;
    private final NameNodeMetadataDTO nameNodeMetadata;
    private final int liveDataNodeCount;
    private final int deadDataNodeCount;
    private final List<DataNodeInfoDTO> dataNodes;
    private final Instant collectedAt;

    public HdfsClusterStatusDTO(String defaultFs, String user, String nameNodeUri, StorageSummaryDTO storage,
                                NameNodeMetadataDTO nameNodeMetadata,
                                int liveDataNodeCount, int deadDataNodeCount,
                                List<DataNodeInfoDTO> dataNodes, Instant collectedAt) {
        this.defaultFs = defaultFs;
        this.user = user;
        this.nameNodeUri = nameNodeUri;
        this.storage = storage;
        this.nameNodeMetadata = nameNodeMetadata;
        this.liveDataNodeCount = liveDataNodeCount;
        this.deadDataNodeCount = deadDataNodeCount;
        this.dataNodes = dataNodes;
        this.collectedAt = collectedAt;
    }

    public String getDefaultFs() {
        return defaultFs;
    }

    public String getUser() {
        return user;
    }

    public String getNameNodeUri() {
        return nameNodeUri;
    }

    public StorageSummaryDTO getStorage() {
        return storage;
    }

    public NameNodeMetadataDTO getNameNodeMetadata() {
        return nameNodeMetadata;
    }

    public int getLiveDataNodeCount() {
        return liveDataNodeCount;
    }

    public int getDeadDataNodeCount() {
        return deadDataNodeCount;
    }

    public List<DataNodeInfoDTO> getDataNodes() {
        return dataNodes;
    }

    public Instant getCollectedAt() {
        return collectedAt;
    }
}
