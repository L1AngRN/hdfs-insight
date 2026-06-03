package com.hdfsmanager.metadata.controller;

import com.hdfsmanager.common.api.ApiResponse;
import com.hdfsmanager.metadata.dto.MetadataHistoryEntry;
import com.hdfsmanager.metadata.service.HBaseMetadataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/metadata/history")
@ConditionalOnBean(HBaseMetadataService.class)
@Tag(name = "HBase Metadata History", description = "Historical analysis snapshots persisted in HBase")
public class MetadataHistoryController {

    private final HBaseMetadataService metadataService;

    public MetadataHistoryController(HBaseMetadataService metadataService) {
        this.metadataService = metadataService;
    }

    @GetMapping("/file")
    @Operation(summary = "Query file metadata history snapshots from HBase")
    public ApiResponse<List<MetadataHistoryEntry>> fileHistory(@RequestParam String path,
                                                               @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(metadataService.queryFileMetadataHistory(path, limit));
    }

    @GetMapping("/directory")
    @Operation(summary = "Query directory analysis history snapshots from HBase")
    public ApiResponse<List<MetadataHistoryEntry>> directoryHistory(@RequestParam String path,
                                                                    @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(metadataService.queryDirectoryAnalysisHistory(path, limit));
    }

    @GetMapping("/log")
    @Operation(summary = "Query log level analysis history snapshots from HBase")
    public ApiResponse<List<MetadataHistoryEntry>> logHistory(@RequestParam String path,
                                                              @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(metadataService.queryLogLevelHistory(path, limit));
    }
}
