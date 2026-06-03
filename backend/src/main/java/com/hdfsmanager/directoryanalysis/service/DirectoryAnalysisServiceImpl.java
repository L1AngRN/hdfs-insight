package com.hdfsmanager.directoryanalysis.service;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.directoryanalysis.dto.AnalysisTaskStatus;
import com.hdfsmanager.directoryanalysis.dto.CountStatResponse;
import com.hdfsmanager.directoryanalysis.dto.DataNodeBlockStatResponse;
import com.hdfsmanager.directoryanalysis.dto.DirectoryAnalysisRequest;
import com.hdfsmanager.directoryanalysis.dto.DirectoryAnalysisTaskResponse;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import com.hdfsmanager.metadata.dto.DirectoryAnalysisSnapshot;
import com.hdfsmanager.metadata.service.HBaseMetadataService;
import org.apache.hadoop.fs.BlockLocation;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.LocatedFileStatus;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.fs.RemoteIterator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Service
public class DirectoryAnalysisServiceImpl implements DirectoryAnalysisService {

    private static final int DEFAULT_MAX_FILES = 1000;
    private static final int MAX_ALLOWED_FILES = 10000;
    private static final List<String> SIZE_BUCKETS = Arrays.asList("0 B", "1 B-1 MB", "1 MB-128 MB", "128 MB-1 GB", ">=1 GB");

    private static final Logger LOG = LoggerFactory.getLogger(DirectoryAnalysisServiceImpl.class);

    private final HdfsFileSystemProvider fileSystemProvider;
    private final ObjectProvider<HBaseMetadataService> metadataServiceProvider;
    private final ExecutorService executorService;
    private final Map<String, DirectoryAnalysisTask> tasks = new ConcurrentHashMap<>();

    public DirectoryAnalysisServiceImpl(HdfsFileSystemProvider fileSystemProvider,
                                        ObjectProvider<HBaseMetadataService> metadataServiceProvider) {
        this.fileSystemProvider = fileSystemProvider;
        this.metadataServiceProvider = metadataServiceProvider;
        this.executorService = Executors.newFixedThreadPool(2);
    }

    @Override
    public DirectoryAnalysisTaskResponse createTask(DirectoryAnalysisRequest request) {
        if (request == null) {
            throw new HdfsOperationException("Directory analysis request must not be empty");
        }
        String path = requireHdfsPath(request.getPath(), "HDFS analysis path must not be empty");
        int maxFiles = normalizeMaxFiles(request.getMaxFiles());
        DirectoryAnalysisTask task = new DirectoryAnalysisTask(UUID.randomUUID().toString(), path, maxFiles,
                request.getIncludeBlockStats() == null || request.getIncludeBlockStats(),
                request.getIncludeFileTypeStats() == null || request.getIncludeFileTypeStats(),
                request.getIncludeSizeBucketStats() == null || request.getIncludeSizeBucketStats());
        tasks.put(task.taskId, task);
        executorService.submit(() -> runTask(task));
        return task.toResponse();
    }

    @Override
    public DirectoryAnalysisTaskResponse getTask(String taskId) {
        if (taskId == null || taskId.trim().isEmpty()) {
            throw new HdfsOperationException("Analysis taskId must not be empty");
        }
        DirectoryAnalysisTask task = tasks.get(taskId);
        if (task == null) {
            throw new HdfsOperationException("Analysis task does not exist: " + taskId);
        }
        return task.toResponse();
    }

    @PreDestroy
    public void shutdown() {
        executorService.shutdownNow();
    }

    private void runTask(DirectoryAnalysisTask task) {
        task.status = AnalysisTaskStatus.RUNNING;
        task.startedAt = Instant.now();
        try (FileSystem fileSystem = createFileSystem()) {
            Path directory = new Path(task.path);
            if (!fileSystem.exists(directory)) {
                throw new HdfsOperationException("HDFS path does not exist: " + task.path);
            }
            if (!fileSystem.isDirectory(directory)) {
                throw new HdfsOperationException("HDFS analysis path is not a directory: " + task.path);
            }
            scanDirectory(fileSystem, directory, task);
            task.status = AnalysisTaskStatus.SUCCESS;
        } catch (RuntimeException | IOException exception) {
            task.status = AnalysisTaskStatus.FAILED;
            task.errorMessage = exception.getMessage();
        } finally {
            task.finishedAt = Instant.now();
            if (task.status == AnalysisTaskStatus.SUCCESS) {
                persistSnapshot(task);
            }
        }
    }

    private void persistSnapshot(DirectoryAnalysisTask task) {
        HBaseMetadataService metadataService = metadataServiceProvider.getIfAvailable();
        if (metadataService == null || !metadataService.isEnabled()) {
            return;
        }
        try {
            List<DirectoryAnalysisSnapshot.DataNodeBlockStat> nodeStats = task.dataNodeBlockStats.entrySet().stream()
                    .map(entry -> new DirectoryAnalysisSnapshot.DataNodeBlockStat(entry.getKey(), entry.getValue()))
                    .collect(Collectors.toList());
            DirectoryAnalysisSnapshot snapshot = new DirectoryAnalysisSnapshot(
                    task.path,
                    task.scannedFileCount,
                    task.totalBlockCount,
                    task.totalBlockInstanceCount,
                    task.truncated,
                    new LinkedHashMap<>(task.fileTypeStats),
                    new LinkedHashMap<>(task.fileSizeBucketStats),
                    nodeStats,
                    task.finishedAt != null ? task.finishedAt : Instant.now());
            metadataService.saveDirectoryAnalysis(snapshot);
        } catch (RuntimeException exception) {
            LOG.warn("Failed to persist directory analysis snapshot for {}: {}", task.path, exception.getMessage());
        }
    }

    private void scanDirectory(FileSystem fileSystem, Path directory, DirectoryAnalysisTask task) throws IOException {
        RemoteIterator<LocatedFileStatus> iterator = fileSystem.listFiles(directory, true);
        while (iterator.hasNext()) {
            if (task.scannedFileCount >= task.scanLimit) {
                task.truncated = true;
                break;
            }
            LocatedFileStatus status = iterator.next();
            task.scannedFileCount++;
            if (task.includeFileTypeStats) {
                task.incrementFileType(extensionOf(status.getPath().getName()));
            }
            if (task.includeSizeBucketStats) {
                task.incrementSizeBucket(sizeBucket(status.getLen()));
            }
            if (task.includeBlockStats) {
                collectBlockStats(status.getBlockLocations(), task);
            }
        }
    }

    private void collectBlockStats(BlockLocation[] locations, DirectoryAnalysisTask task) throws IOException {
        if (locations == null) {
            return;
        }
        task.totalBlockCount += locations.length;
        for (BlockLocation location : locations) {
            String[] hosts = location.getHosts();
            if (hosts == null) {
                continue;
            }
            task.totalBlockInstanceCount += hosts.length;
            for (String host : hosts) {
                task.dataNodeBlockStats.merge(host, 1L, Long::sum);
            }
        }
    }

    private String extensionOf(String fileName) {
        int index = fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "其他";
        }
        return fileName.substring(index).toLowerCase(Locale.ROOT);
    }

    private String sizeBucket(long sizeBytes) {
        if (sizeBytes == 0) {
            return "0 B";
        }
        if (sizeBytes < 1024L * 1024L) {
            return "1 B-1 MB";
        }
        if (sizeBytes < 128L * 1024L * 1024L) {
            return "1 MB-128 MB";
        }
        if (sizeBytes < 1024L * 1024L * 1024L) {
            return "128 MB-1 GB";
        }
        return ">=1 GB";
    }

    private int normalizeMaxFiles(Integer maxFiles) {
        if (maxFiles == null) {
            return DEFAULT_MAX_FILES;
        }
        if (maxFiles <= 0) {
            throw new HdfsOperationException("maxFiles must be greater than 0");
        }
        return Math.min(maxFiles, MAX_ALLOWED_FILES);
    }

    private FileSystem createFileSystem() throws IOException {
        try {
            return fileSystemProvider.createFileSystem();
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

    private static class DirectoryAnalysisTask {
        private final String taskId;
        private final String path;
        private final int scanLimit;
        private final boolean includeBlockStats;
        private final boolean includeFileTypeStats;
        private final boolean includeSizeBucketStats;
        private volatile AnalysisTaskStatus status = AnalysisTaskStatus.PENDING;
        private volatile long scannedFileCount;
        private volatile boolean truncated;
        private final Map<String, Long> fileTypeStats = new LinkedHashMap<>();
        private final Map<String, Long> fileSizeBucketStats = new LinkedHashMap<>();
        private volatile long totalBlockCount;
        private volatile long totalBlockInstanceCount;
        private final Map<String, Long> dataNodeBlockStats = new LinkedHashMap<>();
        private volatile Instant startedAt;
        private volatile Instant finishedAt;
        private volatile String errorMessage;

        private DirectoryAnalysisTask(String taskId, String path, int scanLimit, boolean includeBlockStats,
                                      boolean includeFileTypeStats, boolean includeSizeBucketStats) {
            this.taskId = taskId;
            this.path = path;
            this.scanLimit = scanLimit;
            this.includeBlockStats = includeBlockStats;
            this.includeFileTypeStats = includeFileTypeStats;
            this.includeSizeBucketStats = includeSizeBucketStats;
            for (String bucket : SIZE_BUCKETS) {
                fileSizeBucketStats.put(bucket, 0L);
            }
        }

        private synchronized void incrementFileType(String type) {
            fileTypeStats.merge(type, 1L, Long::sum);
        }

        private synchronized void incrementSizeBucket(String bucket) {
            fileSizeBucketStats.merge(bucket, 1L, Long::sum);
        }

        private synchronized DirectoryAnalysisTaskResponse toResponse() {
            return new DirectoryAnalysisTaskResponse(taskId, path, status, scannedFileCount, scanLimit, truncated,
                    toCountStats(fileTypeStats), toCountStats(fileSizeBucketStats), totalBlockCount,
                    totalBlockInstanceCount, toNodeStats(dataNodeBlockStats), startedAt, finishedAt, errorMessage);
        }

        private List<CountStatResponse> toCountStats(Map<String, Long> stats) {
            if (stats.isEmpty()) {
                return Collections.emptyList();
            }
            return stats.entrySet().stream()
                    .map(entry -> new CountStatResponse(entry.getKey(), entry.getValue()))
                    .collect(Collectors.toList());
        }

        private List<DataNodeBlockStatResponse> toNodeStats(Map<String, Long> stats) {
            if (stats.isEmpty()) {
                return Collections.emptyList();
            }
            return new ArrayList<>(stats.entrySet()).stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(entry -> new DataNodeBlockStatResponse(entry.getKey(), entry.getValue()))
                    .collect(Collectors.toList());
        }
    }
}
