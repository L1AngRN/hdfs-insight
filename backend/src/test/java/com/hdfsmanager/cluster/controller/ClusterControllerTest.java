package com.hdfsmanager.cluster.controller;

import com.hdfsmanager.cluster.dto.HdfsClusterStatusDTO;
import com.hdfsmanager.cluster.dto.NameNodeMetadataDTO;
import com.hdfsmanager.cluster.dto.StorageSummaryDTO;
import com.hdfsmanager.cluster.dto.YarnClusterStatusDTO;
import com.hdfsmanager.cluster.dto.YarnNodeInfoDTO;
import com.hdfsmanager.common.error.GlobalExceptionHandler;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.cluster.service.ClusterStatusService;
import com.hdfsmanager.cluster.service.YarnStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Collections;

import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClusterController.class)
@Import(GlobalExceptionHandler.class)
class ClusterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ClusterStatusService clusterStatusService;

    @MockBean
    private YarnStatusService yarnStatusService;

    @Test
    void getHdfsClusterStatusShouldReturnStatus() throws Exception {
        HdfsClusterStatusDTO response = new HdfsClusterStatusDTO(
                "hdfs://master:8020",
                "hadoop",
                "hdfs://master:8020",
                new StorageSummaryDTO(1000L, 250L, 750L, 25.0),
                new NameNodeMetadataDTO(10L, 3L, 12L, 25L, 2, 134217728L),
                2,
                0,
                Collections.emptyList(),
                Instant.parse("2026-05-10T10:00:00Z")
        );
        when(clusterStatusService.getHdfsClusterStatus()).thenReturn(response);

        mockMvc.perform(get("/cluster/hdfs/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.defaultFs").value("hdfs://master:8020"))
                .andExpect(jsonPath("$.data.storage.usedPercent").value(25.0))
                .andExpect(jsonPath("$.data.nameNodeMetadata.fileCount").value(10))
                .andExpect(jsonPath("$.data.nameNodeMetadata.blockCount").value(12))
                .andExpect(jsonPath("$.data.nameNodeMetadata.defaultReplication").value(2))
                .andExpect(jsonPath("$.data.liveDataNodeCount").value(2))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    @Test
    void getHdfsClusterStatusShouldReturnServiceUnavailableWhenHdfsFails() throws Exception {
        when(clusterStatusService.getHdfsClusterStatus())
                .thenThrow(new HdfsOperationException("Unable to connect to HDFS NameNode hdfs://master:8020"));

        mockMvc.perform(get("/cluster/hdfs/status"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("HDFS_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("Unable to connect to HDFS NameNode hdfs://master:8020"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    @Test
    void getYarnClusterStatusShouldReturnNodeManagers() throws Exception {
        YarnClusterStatusDTO response = new YarnClusterStatusDTO(
                "http://master:8088",
                2,
                2,
                0,
                List.of(
                        new YarnNodeInfoDTO("worker1:45454", "worker1", "http://worker1:8042", "RUNNING",
                                "/default-rack", 1024L, 2048L, 1, "Healthy", Instant.parse("2026-05-10T10:00:00Z")),
                        new YarnNodeInfoDTO("worker2:45454", "worker2", "http://worker2:8042", "RUNNING",
                                "/default-rack", 512L, 2560L, 0, "Healthy", Instant.parse("2026-05-10T10:00:01Z"))
                ),
                Instant.parse("2026-05-10T10:00:02Z")
        );
        when(yarnStatusService.getYarnClusterStatus()).thenReturn(response);

        mockMvc.perform(get("/cluster/yarn/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resourceManagerUrl").value("http://master:8088"))
                .andExpect(jsonPath("$.data.totalNodeManagerCount").value(2))
                .andExpect(jsonPath("$.data.runningNodeManagerCount").value(2))
                .andExpect(jsonPath("$.data.unhealthyNodeManagerCount").value(0))
                .andExpect(jsonPath("$.data.nodes[0].hostName").value("worker1"))
                .andExpect(jsonPath("$.data.nodes[0].state").value("RUNNING"));
    }
}
