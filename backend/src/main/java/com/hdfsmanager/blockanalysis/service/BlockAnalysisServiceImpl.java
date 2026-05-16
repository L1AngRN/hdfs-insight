package com.hdfsmanager.blockanalysis.service;

import com.hdfsmanager.blockanalysis.dto.BlockLocationResponse;
import com.hdfsmanager.blockanalysis.dto.FileBlockAnalysisResponse;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import org.apache.hadoop.fs.BlockLocation;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class BlockAnalysisServiceImpl implements BlockAnalysisService {

    private final HdfsFileSystemProvider fileSystemProvider;

    public BlockAnalysisServiceImpl(HdfsFileSystemProvider fileSystemProvider) {
        this.fileSystemProvider = fileSystemProvider;
    }

    @Override
    public FileBlockAnalysisResponse analyzeFileBlocks(String path) {
        String targetPath = requireHdfsPath(path, "HDFS block analysis path must not be empty");
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(targetPath);
            requireExistingPath(fileSystem, hdfsPath, targetPath);
            FileStatus status = fileSystem.getFileStatus(hdfsPath);
            if (!status.isFile()) {
                throw new HdfsOperationException("Directory does not have block distribution: " + targetPath);
            }
            BlockLocation[] locations = status.getLen() == 0
                    ? new BlockLocation[0]
                    : fileSystem.getFileBlockLocations(status, 0, status.getLen());
            Set<String> nodes = new LinkedHashSet<>();
            List<BlockLocationResponse> blocks = new ArrayList<>();
            for (BlockLocation location : locations) {
                blocks.add(toBlock(location, nodes));
            }
            for (int index = 0; index < blocks.size(); index++) {
                BlockLocationResponse block = blocks.get(index);
                blocks.set(index, new BlockLocationResponse(index + 1, block.getOffset(), block.getLength(),
                        block.getHosts(), block.getNames(), block.getTopologyPaths()));
            }
            return new FileBlockAnalysisResponse(
                    targetPath,
                    status.getLen(),
                    status.getBlockSize(),
                    blocks.size(),
                    status.getReplication(),
                    blocks,
                    nodes.stream().sorted().collect(Collectors.toList())
            );
        } catch (IOException exception) {
            throw wrapIOException("Failed to analyze HDFS file blocks: " + targetPath, exception);
        }
    }

    private BlockLocationResponse toBlock(BlockLocation location, Set<String> nodes) throws IOException {
        List<String> hosts = toList(location.getHosts());
        nodes.addAll(hosts);
        return new BlockLocationResponse(0, location.getOffset(), location.getLength(), hosts,
                toList(location.getNames()), toList(location.getTopologyPaths()));
    }

    private List<String> toList(String[] values) {
        if (values == null || values.length == 0) {
            return Collections.emptyList();
        }
        return Arrays.stream(values).collect(Collectors.toList());
    }

    private FileSystem createFileSystem() {
        try {
            return fileSystemProvider.createFileSystem();
        } catch (IOException exception) {
            throw wrapIOException("Unable to connect to HDFS", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new HdfsOperationException("Interrupted while connecting to HDFS", exception);
        }
    }

    private String requireHdfsPath(String path, String message) {
        if (path == null || path.trim().isEmpty()) {
            throw new HdfsOperationException(message);
        }
        String normalized = path.trim().replace('\\', '/');
        if (!normalized.startsWith("/")) {
            throw new HdfsOperationException("HDFS path must start with /: " + path);
        }
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private void requireExistingPath(FileSystem fileSystem, Path path, String originalPath) throws IOException {
        if (!fileSystem.exists(path)) {
            throw new HdfsOperationException("HDFS path does not exist: " + originalPath);
        }
    }

    private HdfsOperationException wrapIOException(String message, IOException exception) {
        return new HdfsOperationException(message, exception);
    }
}

