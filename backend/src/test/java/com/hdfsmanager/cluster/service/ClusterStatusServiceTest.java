package com.hdfsmanager.cluster.service;

import com.hdfsmanager.config.HadoopProperties;
import com.hdfsmanager.cluster.dto.HdfsClusterStatusDTO;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import org.apache.hadoop.fs.BlockLocation;
import org.apache.hadoop.fs.ContentSummary;
import org.apache.hadoop.fs.FsStatus;
import org.apache.hadoop.fs.LocatedFileStatus;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.fs.RemoteIterator;
import org.apache.hadoop.hdfs.DistributedFileSystem;
import org.apache.hadoop.hdfs.protocol.DatanodeInfo;
import org.apache.hadoop.hdfs.protocol.HdfsConstants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
        LocatedFileStatus fileStatus = mock(LocatedFileStatus.class);
        RemoteIterator<LocatedFileStatus> iterator = mock(RemoteIterator.class);

        when(fileSystemProvider.createFileSystem()).thenReturn(fileSystem);
        when(fileSystem.getUri()).thenReturn(URI.create("hdfs://master:8020"));
        when(fileSystem.getStatus()).thenReturn(new FsStatus(1000L, 250L, 750L));
        when(fileSystem.getContentSummary(any(Path.class)))
                .thenReturn(new ContentSummary.Builder().fileCount(10L).directoryCount(3L).build());
        when(fileSystem.getDefaultReplication(any(Path.class))).thenReturn((short) 2);
        when(fileSystem.getDefaultBlockSize(any(Path.class))).thenReturn(134217728L);
        when(fileSystem.listFiles(any(Path.class), eq(true))).thenReturn(iterator);
        when(iterator.hasNext()).thenReturn(true, false);
        when(iterator.next()).thenReturn(fileStatus);
        when(fileStatus.getBlockLocations()).thenReturn(new BlockLocation[]{new BlockLocation(), new BlockLocation()});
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
        assertThat(status.getNameNodeMetadata().getFileCount()).isEqualTo(10L);
        assertThat(status.getNameNodeMetadata().getDirectoryCount()).isEqualTo(3L);
        assertThat(status.getNameNodeMetadata().getBlockCount()).isEqualTo(2L);
        assertThat(status.getNameNodeMetadata().getMetadataObjectCount()).isEqualTo(15L);
        assertThat(status.getNameNodeMetadata().getDefaultReplication()).isEqualTo(2);
        assertThat(status.getNameNodeMetadata().getDefaultBlockSizeBytes()).isEqualTo(134217728L);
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
