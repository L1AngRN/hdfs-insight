package com.hdfsmanager.cluster.service;

import com.hdfsmanager.cluster.dto.DataNodeInfoDTO;
import com.hdfsmanager.cluster.dto.HdfsClusterStatusDTO;
import com.hdfsmanager.cluster.dto.NameNodeMetadataDTO;
import com.hdfsmanager.cluster.dto.StorageSummaryDTO;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.config.HadoopProperties;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import com.hdfsmanager.util.StorageUnitUtils;
import org.apache.hadoop.fs.ContentSummary;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.FsStatus;
import org.apache.hadoop.fs.LocatedFileStatus;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.fs.RemoteIterator;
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
        try (DistributedFileSystem fileSystem = createDistributedFileSystem()) {
            FsStatus status = fileSystem.getStatus();
            DatanodeInfo[] liveNodes = fileSystem.getDataNodeStats(HdfsConstants.DatanodeReportType.LIVE);
            DatanodeInfo[] deadNodes = fileSystem.getDataNodeStats(HdfsConstants.DatanodeReportType.DEAD);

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
                    fileSystem.getUri().toString(),
                    storage,
                    collectNameNodeMetadata(fileSystem),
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

    private DistributedFileSystem createDistributedFileSystem() throws IOException, InterruptedException {
        FileSystem fileSystem = fileSystemProvider.createFileSystem();
        if (fileSystem instanceof DistributedFileSystem) {
            return (DistributedFileSystem) fileSystem;
        }

        String uri = fileSystem.getUri().toString();
        fileSystem.close();
        throw new HdfsOperationException("Configured default filesystem is not HDFS: " + uri);
    }

    private NameNodeMetadataDTO collectNameNodeMetadata(DistributedFileSystem fileSystem) throws IOException {
        Path root = new Path("/");
        ContentSummary summary = fileSystem.getContentSummary(root);
        long blockCount = countBlocks(fileSystem, root);
        long metadataObjectCount = summary.getFileCount() + summary.getDirectoryCount() + blockCount;
        return new NameNodeMetadataDTO(
                summary.getFileCount(),
                summary.getDirectoryCount(),
                blockCount,
                metadataObjectCount,
                fileSystem.getDefaultReplication(root),
                fileSystem.getDefaultBlockSize(root)
        );
    }

    private long countBlocks(DistributedFileSystem fileSystem, Path root) throws IOException {
        long blockCount = 0L;
        RemoteIterator<LocatedFileStatus> iterator = fileSystem.listFiles(root, true);
        while (iterator.hasNext()) {
            LocatedFileStatus status = iterator.next();
            blockCount += status.getBlockLocations() == null ? 0 : status.getBlockLocations().length;
        }
        return blockCount;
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
