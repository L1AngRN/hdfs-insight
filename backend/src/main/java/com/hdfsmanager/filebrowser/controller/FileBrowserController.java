package com.hdfsmanager.filebrowser.controller;

import com.hdfsmanager.common.api.ApiResponse;
import com.hdfsmanager.filebrowser.dto.DirectorySummaryResponse;
import com.hdfsmanager.filebrowser.dto.FileMetadataResponse;
import com.hdfsmanager.filebrowser.service.FileBrowserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/files")
@Tag(name = "HDFS File Browser", description = "Read-only HDFS metadata browsing APIs")
public class FileBrowserController {

    private final FileBrowserService fileBrowserService;

    public FileBrowserController(FileBrowserService fileBrowserService) {
        this.fileBrowserService = fileBrowserService;
    }

    @GetMapping("/list")
    @Operation(summary = "List one HDFS directory level")
    public ApiResponse<List<FileMetadataResponse>> list(@RequestParam(defaultValue = "/") String path) {
        return ApiResponse.ok(fileBrowserService.list(path));
    }

    @GetMapping("/detail")
    @Operation(summary = "Get HDFS file or directory detail")
    public ApiResponse<FileMetadataResponse> detail(@RequestParam String path) {
        return ApiResponse.ok(fileBrowserService.detail(path));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get HDFS content summary")
    public ApiResponse<DirectorySummaryResponse> summary(@RequestParam(defaultValue = "/") String path) {
        return ApiResponse.ok(fileBrowserService.summary(path));
    }
}
