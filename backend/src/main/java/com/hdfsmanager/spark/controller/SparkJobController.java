package com.hdfsmanager.spark.controller;

import com.hdfsmanager.common.api.ApiResponse;
import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;
import com.hdfsmanager.spark.dto.SparkLogLevelResultResponse;
import com.hdfsmanager.spark.service.SparkJobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/spark/jobs")
@ConditionalOnBean(SparkJobService.class)
@Tag(name = "Spark Jobs", description = "Submit and monitor Spark on YARN log analysis jobs")
public class SparkJobController {

    private final SparkJobService sparkJobService;

    public SparkJobController(SparkJobService sparkJobService) {
        this.sparkJobService = sparkJobService;
    }

    @PostMapping("/log-level")
    @Operation(summary = "Submit a distributed log level analysis job to Spark on YARN")
    public ApiResponse<SparkJobResponse> submitLogLevelJob(@RequestBody SparkJobRequest request) {
        return ApiResponse.ok(sparkJobService.submitLogLevelJob(request));
    }

    @GetMapping("/{jobId}")
    @Operation(summary = "Get the status and stdout/stderr tail of a Spark job")
    public ApiResponse<SparkJobResponse> getJob(@PathVariable String jobId) {
        return ApiResponse.ok(sparkJobService.getJob(jobId));
    }

    @PostMapping("/{jobId}/cancel")
    @Operation(summary = "Cancel a running Spark job submitted via this backend")
    public ApiResponse<SparkJobResponse> cancelJob(@PathVariable String jobId) {
        return ApiResponse.ok(sparkJobService.cancelJob(jobId));
    }

    @GetMapping("/{jobId}/log-level-result")
    @Operation(summary = "Read a completed Spark log level analysis JSON result from HDFS")
    public ApiResponse<SparkLogLevelResultResponse> getLogLevelResult(@PathVariable String jobId) {
        return ApiResponse.ok(sparkJobService.getLogLevelResult(jobId));
    }

    @GetMapping
    @Operation(summary = "List recent Spark jobs submitted via this backend")
    public ApiResponse<List<SparkJobResponse>> listJobs() {
        return ApiResponse.ok(sparkJobService.listJobs());
    }
}
