package com.hdfsmanager.filebrowser.service;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.filebrowser.dto.DirectorySummaryResponse;
import com.hdfsmanager.filebrowser.dto.FileMetadataResponse;
import com.hdfsmanager.filebrowser.dto.HdfsFileType;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import org.apache.hadoop.fs.ContentSummary;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class FileBrowserServiceImpl implements FileBrowserService {

    private final HdfsFileSystemProvider fileSystemProvider;

    public FileBrowserServiceImpl(HdfsFileSystemProvider fileSystemProvider) {
        this.fileSystemProvider = fileSystemProvider;
    }

    @Override
    public List<FileMetadataResponse> list(String path) {
        String targetPath = requireHdfsPath(path, "HDFS list path must not be empty");
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(targetPath);
            requireExistingPath(fileSystem, hdfsPath, targetPath);
            if (!fileSystem.isDirectory(hdfsPath)) {
                throw new HdfsOperationException("HDFS path is not a directory: " + targetPath);
            }
            return Arrays.stream(fileSystem.listStatus(hdfsPath))
                    .sorted(Comparator.comparing(FileStatus::isFile).thenComparing(status -> status.getPath().getName()))
                    .map(this::toMetadata)
                    .collect(Collectors.toList());
        } catch (IOException exception) {
            throw wrapIOException("Failed to list HDFS directory: " + targetPath, exception);
        }
    }

    @Override
    public FileMetadataResponse detail(String path) {
        String targetPath = requireHdfsPath(path, "HDFS detail path must not be empty");
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(targetPath);
            requireExistingPath(fileSystem, hdfsPath, targetPath);
            return toMetadata(fileSystem.getFileStatus(hdfsPath));
        } catch (IOException exception) {
            throw wrapIOException("Failed to get HDFS path detail: " + targetPath, exception);
        }
    }

    @Override
    public DirectorySummaryResponse summary(String path) {
        String targetPath = requireHdfsPath(path, "HDFS summary path must not be empty");
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(targetPath);
            requireExistingPath(fileSystem, hdfsPath, targetPath);
            ContentSummary summary = fileSystem.getContentSummary(hdfsPath);
            return new DirectorySummaryResponse(
                    targetPath,
                    summary.getLength(),
                    summary.getFileCount(),
                    summary.getDirectoryCount(),
                    summary.getQuota(),
                    summary.getSpaceConsumed(),
                    summary.getSpaceQuota()
            );
        } catch (IOException exception) {
            throw wrapIOException("Failed to get HDFS content summary: " + targetPath, exception);
        }
    }

    private FileMetadataResponse toMetadata(FileStatus status) {
        boolean file = status.isFile();
        return new FileMetadataResponse(
                status.getPath().getName().isEmpty() ? "/" : status.getPath().getName(),
                status.getPath().toUri().getPath(),
                file ? HdfsFileType.FILE : HdfsFileType.DIRECTORY,
                file ? status.getLen() : null,
                status.getPermission() == null ? null : status.getPermission().toString(),
                status.getOwner(),
                status.getGroup(),
                file ? status.getReplication() : null,
                file ? status.getBlockSize() : null,
                toInstant(status.getModificationTime()),
                toInstant(status.getAccessTime())
        );
    }

    private Instant toInstant(long epochMillis) {
        return epochMillis <= 0 ? null : Instant.ofEpochMilli(epochMillis);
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
