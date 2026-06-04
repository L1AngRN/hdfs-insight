package com.hdfsmanager.cluster.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.hdfsmanager.common.error.YarnOperationException;
import com.hdfsmanager.config.YarnProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Component
public class RestYarnResourceManagerClient implements YarnResourceManagerClient {

    private final YarnProperties properties;
    private final RestTemplate restTemplate;

    public RestYarnResourceManagerClient(YarnProperties properties, RestTemplateBuilder restTemplateBuilder) {
        this.properties = properties;
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofMillis(properties.getConnectionTimeoutMs()))
                .setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMs()))
                .build();
    }

    @Override
    public JsonNode getNodeManagers() {
        String endpoint = normalizeBaseUrl(properties.getResourceManagerRestUrl()) + "/ws/v1/cluster/nodes";
        try {
            return restTemplate.getForObject(endpoint, JsonNode.class);
        } catch (RestClientException exception) {
            throw new YarnOperationException("Unable to connect to YARN ResourceManager " + properties.getResourceManagerRestUrl(), exception);
        }
    }

    private String normalizeBaseUrl(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
