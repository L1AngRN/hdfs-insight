package com.example.hdfsmanager.controller;

import com.example.hdfsmanager.dto.ApiResponse;
import com.example.hdfsmanager.dto.HdfsClusterStatusDTO;
import com.example.hdfsmanager.service.ClusterStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cluster")
@Tag(name = "Cluster", description = "HDFS cluster monitoring APIs")
public class ClusterController {

    private final ClusterStatusService clusterStatusService;

    public ClusterController(ClusterStatusService clusterStatusService) {
        this.clusterStatusService = clusterStatusService;
    }

    @GetMapping("/hdfs/status")
    @Operation(summary = "Get HDFS cluster status", description = "Returns NameNode connectivity, storage capacity, and DataNode status by using Hadoop Java APIs.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "HDFS status returned successfully",
                    content = @Content(schema = @Schema(implementation = HdfsClusterStatusDTO.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "HDFS NameNode is unavailable")
    })
    public ApiResponse<HdfsClusterStatusDTO> getHdfsClusterStatus() {
        return ApiResponse.ok(clusterStatusService.getHdfsClusterStatus());
    }
}
