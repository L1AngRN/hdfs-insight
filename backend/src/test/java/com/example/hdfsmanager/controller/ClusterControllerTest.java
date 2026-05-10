package com.example.hdfsmanager.controller;

import com.example.hdfsmanager.dto.HdfsClusterStatusDTO;
import com.example.hdfsmanager.dto.StorageSummaryDTO;
import com.example.hdfsmanager.exception.GlobalExceptionHandler;
import com.example.hdfsmanager.exception.HdfsOperationException;
import com.example.hdfsmanager.service.ClusterStatusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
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

    @Test
    void getHdfsClusterStatusShouldReturnStatus() throws Exception {
        HdfsClusterStatusDTO response = new HdfsClusterStatusDTO(
                "hdfs://master:8020",
                "hadoop",
                "hdfs://master:8020",
                new StorageSummaryDTO(1000L, 250L, 750L, 25.0),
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
}
