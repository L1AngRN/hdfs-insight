package com.hdfsmanager.cluster.service;

import com.fasterxml.jackson.databind.JsonNode;

public interface YarnResourceManagerClient {

    JsonNode getNodeManagers();

    JsonNode getApplication(String applicationId);

    void killApplication(String applicationId);
}
