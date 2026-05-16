package com.hdfsmanager.directoryanalysis.controller;

import com.hdfsmanager.common.api.ApiResponse;
import com.hdfsmanager.directoryanalysis.dto.DirectoryAnalysisRequest;
import com.hdfsmanager.directoryanalysis.dto.DirectoryAnalysisTaskResponse;
import com.hdfsmanager.directoryanalysis.service.DirectoryAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/analysis/tasks")
@Tag(name = "HDFS Directory Analysis", description = "Asynchronous bounded HDFS directory analysis APIs")
public class DirectoryAnalysisController {

    private final DirectoryAnalysisService directoryAnalysisService;

    public DirectoryAnalysisController(DirectoryAnalysisService directoryAnalysisService) {
        this.directoryAnalysisService = directoryAnalysisService;
    }

    @PostMapping
    @Operation(summary = "Create bounded directory analysis task")
    public ApiResponse<DirectoryAnalysisTaskResponse> createTask(@RequestBody DirectoryAnalysisRequest request) {
        return ApiResponse.ok(directoryAnalysisService.createTask(request));
    }

    @GetMapping("/{taskId}")
    @Operation(summary = "Get directory analysis task status and result")
    public ApiResponse<DirectoryAnalysisTaskResponse> getTask(@PathVariable String taskId) {
        return ApiResponse.ok(directoryAnalysisService.getTask(taskId));
    }
}
