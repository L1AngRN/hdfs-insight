package com.hdfsmanager.blockanalysis.controller;

import com.hdfsmanager.blockanalysis.dto.FileBlockAnalysisResponse;
import com.hdfsmanager.blockanalysis.service.BlockAnalysisService;
import com.hdfsmanager.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/files")
@Tag(name = "HDFS Block Analysis", description = "On-demand single-file HDFS block location APIs")
public class BlockAnalysisController {

    private final BlockAnalysisService blockAnalysisService;

    public BlockAnalysisController(BlockAnalysisService blockAnalysisService) {
        this.blockAnalysisService = blockAnalysisService;
    }

    @GetMapping("/blocks")
    @Operation(summary = "Analyze one HDFS file block distribution")
    public ApiResponse<FileBlockAnalysisResponse> blocks(@RequestParam String path) {
        return ApiResponse.ok(blockAnalysisService.analyzeFileBlocks(path));
    }
}
