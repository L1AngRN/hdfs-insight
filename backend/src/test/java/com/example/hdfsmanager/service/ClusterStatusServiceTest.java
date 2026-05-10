package com.example.hdfsmanager.service;

import com.example.hdfsmanager.config.HadoopProperties;
import com.example.hdfsmanager.dto.HdfsClusterStatusDTO;
import com.example.hdfsmanager.exception.HdfsOperationException;
import com.example.hdfsmanager.service.impl.ClusterStatusServiceImpl;
import org.apache.hadoop.fs.FsStatus;
import org.apache.hadoop.hdfs.DistributedFileSystem;
import org.apache.hadoop.hdfs.protocol.DatanodeInfo;
import org.apache.hadoop.hdfs.protocol.HdfsConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClusterStatusServiceTest {

    private HdfsFileSystemProvider fileSystemProvider;
    private ClusterStatusServiceImpl clusterStatusService;

    @BeforeEach
    void setUp() {
        HadoopProperties properties = new HadoopProperties();
        properties.setDefaultFs("hdfs://master:8020");
        properties.setUser("hadoop");
        properties.setConfigDir("classpath:hadoop");
        fileSystemProvider = mock(HdfsFileSystemProvider.class);
        clusterStatusService = new ClusterStatusServiceImpl(fileSystemProvider, properties);
    }

    @Test
    void getHdfsClusterStatusShouldMapHadoopStatus() throws Exception {
        DistributedFileSystem fileSystem = mock(DistributedFileSystem.class);
        DatanodeInfo liveNode = mock(DatanodeInfo.class);

        when(fileSystemProvider.createFileSystem()).thenReturn(fileSystem);
        when(fileSystem.getUri()).thenReturn(URI.create("hdfs://master:8020"));
        when(fileSystem.getStatus()).thenReturn(new FsStatus(1000L, 250L, 750L));
        when(fileSystem.getDataNodeStats(HdfsConstants.DatanodeReportType.LIVE)).thenReturn(new DatanodeInfo[]{liveNode});
        when(fileSystem.getDataNodeStats(HdfsConstants.DatanodeReportType.DEAD)).thenReturn(new DatanodeInfo[0]);
        when(liveNode.getName()).thenReturn("worker1:9866");
        when(liveNode.getHostName()).thenReturn("worker1");
        when(liveNode.getNetworkLocation()).thenReturn("/default-rack");
        when(liveNode.getCapacity()).thenReturn(1000L);
        when(liveNode.getDfsUsed()).thenReturn(200L);
        when(liveNode.getNonDfsUsed()).thenReturn(50L);
        when(liveNode.getRemaining()).thenReturn(750L);
        when(liveNode.getXceiverCount()).thenReturn(1);
        when(liveNode.getLastUpdate()).thenReturn(1778407200000L);

        HdfsClusterStatusDTO status = clusterStatusService.getHdfsClusterStatus();

        assertThat(status.getDefaultFs()).isEqualTo("hdfs://master:8020");
        assertThat(status.getUser()).isEqualTo("hadoop");
        assertThat(status.getStorage().getUsedPercent()).isEqualTo(25.0);
        assertThat(status.getLiveDataNodeCount()).isEqualTo(1);
        assertThat(status.getDeadDataNodeCount()).isZero();
        assertThat(status.getDataNodes()).hasSize(1);
        assertThat(status.getDataNodes().get(0).getHostName()).isEqualTo("worker1");
        assertThat(status.getDataNodes().get(0).getStatus()).isEqualTo("LIVE");
        assertThat(status.getDataNodes().get(0).getUsedPercent()).isEqualTo(20.0);
    }

    @Test
    void getHdfsClusterStatusShouldWrapIOException() throws Exception {
        when(fileSystemProvider.createFileSystem()).thenThrow(new IOException("connection refused"));

        assertThatThrownBy(() -> clusterStatusService.getHdfsClusterStatus())
                .isInstanceOf(HdfsOperationException.class)
                .hasMessage("Unable to connect to HDFS NameNode hdfs://master:8020");
    }
}
