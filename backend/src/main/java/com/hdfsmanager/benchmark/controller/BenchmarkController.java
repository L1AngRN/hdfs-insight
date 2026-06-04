package com.hdfsmanager.benchmark.controller;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;
import com.hdfsmanager.benchmark.service.BenchmarkService;
import com.hdfsmanager.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import com.hdfsmanager.metadata.dto.MetadataHistoryEntry;

@RestController
@RequestMapping("/benchmark")
@Tag(name = "Performance Benchmark", description = "Single-machine vs Spark distributed log analysis comparison")
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    public BenchmarkController(BenchmarkService benchmarkService) {
        this.benchmarkService = benchmarkService;
    }

    @PostMapping("/log-level")
    @Operation(summary = "Run a log level analysis benchmark on single-machine and Spark on YARN")
    public ApiResponse<BenchmarkResponse> runLogLevelBenchmark(@RequestBody BenchmarkRequest request) {
        return ApiResponse.ok(benchmarkService.runLogLevelBenchmark(request));
    }

    @GetMapping("/history")
    @Operation(summary = "Query benchmark history snapshots from HBase")
    public ApiResponse<List<MetadataHistoryEntry>> benchmarkHistory(@RequestParam String path,
                                                                    @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(benchmarkService.queryBenchmarkHistory(path, limit));
    }
}
