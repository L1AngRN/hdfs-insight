package com.hdfsmanager.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.validation.constraints.NotBlank;

@Validated
@ConfigurationProperties(prefix = "yarn")
public class YarnProperties {

    @NotBlank
    private String resourceManagerRestUrl;

    private int connectionTimeoutMs = 5000;

    private int readTimeoutMs = 10000;

    public String getResourceManagerRestUrl() {
        return resourceManagerRestUrl;
    }

    public void setResourceManagerRestUrl(String resourceManagerRestUrl) {
        this.resourceManagerRestUrl = resourceManagerRestUrl;
    }

    public int getConnectionTimeoutMs() {
        return connectionTimeoutMs;
    }

    public void setConnectionTimeoutMs(int connectionTimeoutMs) {
        this.connectionTimeoutMs = connectionTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }
}
