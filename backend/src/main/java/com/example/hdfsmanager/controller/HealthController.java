package com.example.hdfsmanager.controller;

import com.example.hdfsmanager.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/health")
@Tag(name = "Health", description = "Backend health check API")
public class HealthController {

    @GetMapping
    @Operation(summary = "Get backend health status", description = "Returns the backend service status and current server timestamp.")
    public HealthResponse health() {
        return new HealthResponse("UP", "hdfs-manager-backend", Instant.now());
    }
}
