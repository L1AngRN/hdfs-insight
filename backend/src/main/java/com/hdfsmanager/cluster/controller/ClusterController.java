package com.hdfsmanager.cluster.controller;

import com.hdfsmanager.common.api.ApiResponse;
import com.hdfsmanager.cluster.dto.HdfsClusterStatusDTO;
import com.hdfsmanager.cluster.dto.YarnClusterStatusDTO;
import com.hdfsmanager.cluster.service.ClusterStatusService;
import com.hdfsmanager.cluster.service.YarnStatusService;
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
    private final YarnStatusService yarnStatusService;

    public ClusterController(ClusterStatusService clusterStatusService, YarnStatusService yarnStatusService) {
        this.clusterStatusService = clusterStatusService;
        this.yarnStatusService = yarnStatusService;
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

    @GetMapping("/yarn/status")
    @Operation(summary = "Get YARN cluster status", description = "Returns ResourceManager connectivity and NodeManager states through the YARN ResourceManager REST API.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "YARN status returned successfully",
                    content = @Content(schema = @Schema(implementation = YarnClusterStatusDTO.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503", description = "YARN ResourceManager is unavailable")
    })
    public ApiResponse<YarnClusterStatusDTO> getYarnClusterStatus() {
        return ApiResponse.ok(yarnStatusService.getYarnClusterStatus());
    }
}
