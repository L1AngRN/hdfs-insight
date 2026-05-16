package com.hdfsmanager.loganalysis.controller;

import com.hdfsmanager.common.api.ApiResponse;
import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;
import com.hdfsmanager.loganalysis.service.LogAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/log-analysis")
@Tag(name = "HDFS Log Analysis", description = "Tail-sampled HDFS log level analysis APIs")
public class LogAnalysisController {

    private final LogAnalysisService logAnalysisService;

    public LogAnalysisController(LogAnalysisService logAnalysisService) {
        this.logAnalysisService = logAnalysisService;
    }

    @GetMapping("/levels")
    @Operation(summary = "Analyze log levels from tail sample")
    public ApiResponse<LogLevelAnalysisResponse> levels(@RequestParam String path,
                                                        @RequestParam(required = false) Long maxBytes,
                                                        @RequestParam(defaultValue = "tail") String sample) {
        return ApiResponse.ok(logAnalysisService.analyzeLevels(path, maxBytes, sample));
    }
}
