package com.hdfsmanager.cluster.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.hdfsmanager.common.error.YarnOperationException;
import com.hdfsmanager.config.YarnProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;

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

    @Override
    public JsonNode getApplication(String applicationId) {
        String endpoint = normalizeBaseUrl(properties.getResourceManagerRestUrl())
                + "/ws/v1/cluster/apps/" + applicationId;
        try {
            return restTemplate.getForObject(endpoint, JsonNode.class);
        } catch (RestClientException exception) {
            throw new YarnOperationException("Unable to query YARN application " + applicationId, exception);
        }
    }

    @Override
    public JsonNode getApplications(String states) {
        String endpoint = normalizeBaseUrl(properties.getResourceManagerRestUrl()) + "/ws/v1/cluster/apps";
        if (states != null && !states.trim().isEmpty()) {
            endpoint = endpoint + "?states=" + states.trim();
        }
        try {
            return restTemplate.getForObject(endpoint, JsonNode.class);
        } catch (RestClientException exception) {
            throw new YarnOperationException("Unable to query YARN applications", exception);
        }
    }

    @Override
    public void killApplication(String applicationId) {
        String endpoint = normalizeBaseUrl(properties.getResourceManagerRestUrl())
                + "/ws/v1/cluster/apps/" + applicationId + "/state";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> entity = new HttpEntity<>(Collections.singletonMap("state", "KILLED"), headers);
        try {
            restTemplate.put(endpoint, entity);
        } catch (RestClientException exception) {
            throw new YarnOperationException("Unable to kill YARN application " + applicationId, exception);
        }
    }

    private String normalizeBaseUrl(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
