package com.hdfsmanager.cluster.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.hdfsmanager.cluster.dto.YarnClusterStatusDTO;
import com.hdfsmanager.cluster.dto.YarnNodeInfoDTO;
import com.hdfsmanager.common.error.YarnOperationException;
import com.hdfsmanager.config.YarnProperties;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class YarnStatusServiceImpl implements YarnStatusService {

    private static final String RUNNING = "RUNNING";

    private final YarnResourceManagerClient resourceManagerClient;
    private final YarnProperties properties;

    public YarnStatusServiceImpl(YarnResourceManagerClient resourceManagerClient, YarnProperties properties) {
        this.resourceManagerClient = resourceManagerClient;
        this.properties = properties;
    }

    @Override
    public YarnClusterStatusDTO getYarnClusterStatus() {
        JsonNode response = resourceManagerClient.getNodeManagers();
        if (response == null) {
            throw new YarnOperationException("YARN ResourceManager returned an empty node list");
        }

        List<YarnNodeInfoDTO> nodes = parseNodes(response);
        int runningCount = (int) nodes.stream().filter(node -> RUNNING.equalsIgnoreCase(node.getState())).count();

        return new YarnClusterStatusDTO(
                properties.getResourceManagerRestUrl(),
                nodes.size(),
                runningCount,
                nodes.size() - runningCount,
                nodes,
                Instant.now()
        );
    }

    private List<YarnNodeInfoDTO> parseNodes(JsonNode response) {
        JsonNode nodeArray = response.path("nodes").path("node");
        List<YarnNodeInfoDTO> nodes = new ArrayList<>();
        if (!nodeArray.isArray()) {
            return nodes;
        }

        for (JsonNode node : nodeArray) {
            nodes.add(new YarnNodeInfoDTO(
                    text(node, "id"),
                    text(node, "nodeHost"),
                    text(node, "nodeHTTPAddress"),
                    text(node, "state"),
                    text(node, "rack"),
                    number(node, "usedMemoryMB"),
                    number(node, "availMemoryMB"),
                    (int) number(node, "numContainers"),
                    text(node, "healthReport"),
                    instant(node, "lastHealthUpdate")
            ));
        }
        return nodes;
    }

    private String text(JsonNode node, String fieldName) {
        JsonNode value = node.get(fieldName);
        return value == null || value.isNull() ? "" : value.asText();
    }

    private long number(JsonNode node, String fieldName) {
        JsonNode value = node.get(fieldName);
        return value == null || !value.isNumber() ? 0L : value.asLong();
    }

    private Instant instant(JsonNode node, String fieldName) {
        long millis = number(node, fieldName);
        return millis > 0 ? Instant.ofEpochMilli(millis) : null;
    }
}
