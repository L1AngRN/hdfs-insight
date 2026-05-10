package com.example.hdfsmanager.service.impl;

import com.example.hdfsmanager.config.HadoopProperties;
import com.example.hdfsmanager.dto.DataNodeInfoDTO;
import com.example.hdfsmanager.dto.HdfsClusterStatusDTO;
import com.example.hdfsmanager.dto.StorageSummaryDTO;
import com.example.hdfsmanager.exception.HdfsOperationException;
import com.example.hdfsmanager.service.ClusterStatusService;
import com.example.hdfsmanager.service.HdfsFileSystemProvider;
import com.example.hdfsmanager.util.StorageUnitUtils;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.FsStatus;
import org.apache.hadoop.hdfs.DistributedFileSystem;
import org.apache.hadoop.hdfs.protocol.DatanodeInfo;
import org.apache.hadoop.hdfs.protocol.HdfsConstants;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class ClusterStatusServiceImpl implements ClusterStatusService {

    private final HdfsFileSystemProvider fileSystemProvider;
    private final HadoopProperties properties;

    public ClusterStatusServiceImpl(HdfsFileSystemProvider fileSystemProvider, HadoopProperties properties) {
        this.fileSystemProvider = fileSystemProvider;
        this.properties = properties;
    }

    @Override
    public HdfsClusterStatusDTO getHdfsClusterStatus() {
        try (FileSystem fileSystem = fileSystemProvider.createFileSystem()) {
            if (!(fileSystem instanceof DistributedFileSystem)) {
                throw new HdfsOperationException("Configured default filesystem is not HDFS: " + fileSystem.getUri());
            }

            DistributedFileSystem distributedFileSystem = (DistributedFileSystem) fileSystem;
            FsStatus status = distributedFileSystem.getStatus();
            DatanodeInfo[] liveNodes = distributedFileSystem.getDataNodeStats(HdfsConstants.DatanodeReportType.LIVE);
            DatanodeInfo[] deadNodes = distributedFileSystem.getDataNodeStats(HdfsConstants.DatanodeReportType.DEAD);

            StorageSummaryDTO storage = new StorageSummaryDTO(
                    status.getCapacity(),
                    status.getUsed(),
                    status.getRemaining(),
                    StorageUnitUtils.usedPercent(status.getUsed(), status.getCapacity())
            );

            List<DataNodeInfoDTO> dataNodes = new ArrayList<>();
            addDataNodes(dataNodes, liveNodes, "LIVE");
            addDataNodes(dataNodes, deadNodes, "DEAD");

            return new HdfsClusterStatusDTO(
                    properties.getDefaultFs(),
                    properties.getUser(),
                    distributedFileSystem.getUri().toString(),
                    storage,
                    liveNodes.length,
                    deadNodes.length,
                    dataNodes,
                    Instant.now()
            );
        } catch (HdfsOperationException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new HdfsOperationException("Unable to connect to HDFS NameNode " + properties.getDefaultFs(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new HdfsOperationException("Interrupted while connecting to HDFS NameNode " + properties.getDefaultFs(), exception);
        }
    }

    private void addDataNodes(List<DataNodeInfoDTO> dataNodes, DatanodeInfo[] nodes, String nodeStatus) {
        for (DatanodeInfo node : nodes) {
            dataNodes.add(toDataNodeInfo(node, nodeStatus));
        }
    }

    private DataNodeInfoDTO toDataNodeInfo(DatanodeInfo node, String nodeStatus) {
        return new DataNodeInfoDTO(
                node.getName(),
                node.getHostName(),
                node.getNetworkLocation(),
                nodeStatus,
                node.getCapacity(),
                node.getDfsUsed(),
                node.getNonDfsUsed(),
                node.getRemaining(),
                StorageUnitUtils.usedPercent(node.getDfsUsed(), node.getCapacity()),
                node.getXceiverCount(),
                Instant.ofEpochMilli(node.getLastUpdate())
        );
    }
}
