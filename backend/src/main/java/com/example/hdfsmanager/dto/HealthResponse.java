package com.example.hdfsmanager.dto;

import java.time.Instant;

public class HealthResponse {

    private final String status;
    private final String service;
    private final Instant timestamp;

    public HealthResponse(String status, String service, Instant timestamp) {
        this.status = status;
        this.service = service;
        this.timestamp = timestamp;
    }

    public String getStatus() {
        return status;
    }

    public String getService() {
        return service;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
