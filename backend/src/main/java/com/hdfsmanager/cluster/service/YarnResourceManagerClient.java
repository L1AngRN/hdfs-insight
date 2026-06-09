package com.hdfsmanager.cluster.service;

import com.fasterxml.jackson.databind.JsonNode;

public interface YarnResourceManagerClient {

    JsonNode getNodeManagers();

    JsonNode getApplication(String applicationId);

    JsonNode getApplications(String states);

    void killApplication(String applicationId);
}
