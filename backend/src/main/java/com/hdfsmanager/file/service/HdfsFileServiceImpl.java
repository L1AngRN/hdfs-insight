package com.hdfsmanager.file.service;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.file.dto.AppendFileRequest;
import com.hdfsmanager.file.dto.FileOperationResult;
import com.hdfsmanager.file.dto.MoveFileRequest;
import com.hdfsmanager.file.dto.RenameFileRequest;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.IOUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

@Service
public class HdfsFileServiceImpl implements HdfsFileService {

    private static final int COPY_BUFFER_SIZE = 8192;

    private final HdfsFileSystemProvider fileSystemProvider;

    public HdfsFileServiceImpl(HdfsFileSystemProvider fileSystemProvider) {
        this.fileSystemProvider = fileSystemProvider;
    }

    @Override
    public FileOperationResult mkdir(String path) {
        String targetPath = requireHdfsPath(path, "HDFS directory path must not be empty");
        try (FileSystem fileSystem = createFileSystem()) {
            Path directory = new Path(targetPath);
            if (!fileSystem.mkdirs(directory)) {
                throw new HdfsOperationException("Failed to create HDFS directory: " + targetPath);
            }
            return FileOperationResult.success("MKDIR", null, targetPath, "Created HDFS directory");
        } catch (IOException exception) {
            throw wrapIOException("Failed to create HDFS directory: " + targetPath, exception);
        }
    }

    @Override
    public FileOperationResult upload(MultipartFile file, String targetDirectory, boolean overwrite) {
        validateUploadFile(file);
        String directory = requireHdfsPath(targetDirectory, "HDFS target directory must not be empty");
        String targetPath = joinPath(directory, sanitizeFileName(file.getOriginalFilename()));
        return writeMultipartFile(file, targetPath, overwrite, "UPLOAD", "Uploaded file to HDFS");
    }

    @Override
    public void download(String path, OutputStream outputStream) {
        String sourcePath = requireHdfsPath(path, "HDFS download path must not be empty");
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(sourcePath);
            requireExistingFile(fileSystem, hdfsPath, sourcePath);
            try (FSDataInputStream inputStream = fileSystem.open(hdfsPath)) {
                IOUtils.copyBytes(inputStream, outputStream, COPY_BUFFER_SIZE, false);
            }
        } catch (IOException exception) {
            throw wrapIOException("Failed to download HDFS file: " + sourcePath, exception);
        }
    }

    @Override
    public FileOperationResult delete(String path, boolean recursive) {
        String sourcePath = requireHdfsPath(path, "HDFS delete path must not be empty");
        rejectRootPath(sourcePath, "Refusing to delete HDFS root path");
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(sourcePath);
            requireExistingPath(fileSystem, hdfsPath, sourcePath);
            if (!fileSystem.delete(hdfsPath, recursive)) {
                throw new HdfsOperationException("Failed to delete HDFS path: " + sourcePath);
            }
            return FileOperationResult.success("DELETE", sourcePath, null, "Deleted HDFS path");
        } catch (IOException exception) {
            throw wrapIOException("Failed to delete HDFS path: " + sourcePath, exception);
        }
    }

    @Override
    public FileOperationResult rename(RenameFileRequest request) {
        if (request == null) {
            throw new HdfsOperationException("Rename request must not be empty");
        }
        String sourcePath = requireHdfsPath(request.getSourcePath(), "HDFS source path must not be empty");
        rejectRootPath(sourcePath, "Refusing to rename HDFS root path");
        String newName = sanitizeFileName(request.getNewName());
        String targetPath = joinPath(parentPath(sourcePath), newName);
        return renamePath(sourcePath, targetPath, "RENAME", "Renamed HDFS path");
    }

    @Override
    public FileOperationResult move(MoveFileRequest request) {
        if (request == null) {
            throw new HdfsOperationException("Move request must not be empty");
        }
        String sourcePath = requireHdfsPath(request.getSourcePath(), "HDFS source path must not be empty");
        String targetPath = requireHdfsPath(request.getTargetPath(), "HDFS target path must not be empty");
        rejectRootPath(sourcePath, "Refusing to move HDFS root path");
        return renamePath(sourcePath, targetPath, "MOVE", "Moved HDFS path");
    }

    @Override
    public FileOperationResult overwrite(MultipartFile file, String targetPath) {
        validateUploadFile(file);
        String path = requireHdfsPath(targetPath, "HDFS overwrite path must not be empty");
        rejectRootPath(path, "Refusing to overwrite HDFS root path");
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(path);
            requireExistingFile(fileSystem, hdfsPath, path);
            if (!fileSystem.delete(hdfsPath, false)) {
                throw new HdfsOperationException("Failed to delete original HDFS file before overwrite: " + path);
            }
            try (FSDataOutputStream outputStream = fileSystem.create(hdfsPath, false)) {
                IOUtils.copyBytes(file.getInputStream(), outputStream, COPY_BUFFER_SIZE, false);
            }
            return FileOperationResult.success("OVERWRITE", path, path, "Deleted original file and uploaded replacement to HDFS");
        } catch (IOException exception) {
            throw wrapIOException("Failed to overwrite HDFS file: " + path, exception);
        }
    }

    @Override
    public FileOperationResult append(AppendFileRequest request) {
        if (request == null) {
            throw new HdfsOperationException("Append request must not be empty");
        }
        String targetPath = requireHdfsPath(request.getPath(), "HDFS append path must not be empty");
        rejectRootPath(targetPath, "Refusing to append HDFS root path");
        String content = request.getContent() == null ? "" : request.getContent();
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(targetPath);
            requireExistingPath(fileSystem, hdfsPath, targetPath);
            try (FSDataOutputStream outputStream = fileSystem.append(hdfsPath);
                 ByteArrayInputStream inputStream = new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8))) {
                IOUtils.copyBytes(inputStream, outputStream, COPY_BUFFER_SIZE, false);
            }
            return FileOperationResult.success("APPEND", null, targetPath, "Appended content to HDFS file");
        } catch (IOException exception) {
            throw wrapIOException("Failed to append HDFS file: " + targetPath, exception);
        }
    }

    private FileOperationResult writeMultipartFile(MultipartFile file, String targetPath, boolean overwrite, String operation, String message) {
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(targetPath);
            if (!overwrite && fileSystem.exists(hdfsPath)) {
                throw new HdfsOperationException("HDFS target path already exists: " + targetPath);
            }
            try (FSDataOutputStream outputStream = fileSystem.create(hdfsPath, overwrite)) {
                IOUtils.copyBytes(file.getInputStream(), outputStream, COPY_BUFFER_SIZE, false);
            }
            return FileOperationResult.success(operation, null, targetPath, message);
        } catch (IOException exception) {
            throw wrapIOException("Failed to write HDFS file: " + targetPath, exception);
        }
    }

    private FileOperationResult renamePath(String sourcePath, String targetPath, String operation, String message) {
        try (FileSystem fileSystem = createFileSystem()) {
            Path source = new Path(sourcePath);
            Path target = new Path(targetPath);
            requireExistingPath(fileSystem, source, sourcePath);
            if (fileSystem.exists(target)) {
                throw new HdfsOperationException("HDFS target path already exists: " + targetPath);
            }
            if (!fileSystem.rename(source, target)) {
                throw new HdfsOperationException("Failed to " + operation.toLowerCase() + " HDFS path: " + sourcePath);
            }
            return FileOperationResult.success(operation, sourcePath, targetPath, message);
        } catch (IOException exception) {
            throw wrapIOException("Failed to " + operation.toLowerCase() + " HDFS path: " + sourcePath, exception);
        }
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

    private void validateUploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new HdfsOperationException("Upload file must not be empty");
        }
    }

    private String sanitizeFileName(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new HdfsOperationException("File name must not be empty");
        }
        String normalized = fileName.replace('\\', '/');
        String name = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name) || name.contains("/")) {
            throw new HdfsOperationException("Invalid file name: " + fileName);
        }
        return name;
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

    private void rejectRootPath(String path, String message) {
        if ("/".equals(path)) {
            throw new HdfsOperationException(message);
        }
    }

    private String joinPath(String directory, String name) {
        if ("/".equals(directory)) {
            return "/" + name;
        }
        return directory + "/" + name;
    }

    private String parentPath(String path) {
        int lastSlashIndex = path.lastIndexOf('/');
        if (lastSlashIndex <= 0) {
            return "/";
        }
        return path.substring(0, lastSlashIndex);
    }

    private void requireExistingPath(FileSystem fileSystem, Path path, String originalPath) throws IOException {
        if (!fileSystem.exists(path)) {
            throw new HdfsOperationException("HDFS path does not exist: " + originalPath);
        }
    }

    private void requireExistingFile(FileSystem fileSystem, Path path, String originalPath) throws IOException {
        requireExistingPath(fileSystem, path, originalPath);
        if (!fileSystem.isFile(path)) {
            throw new HdfsOperationException("HDFS path is not a file: " + originalPath);
        }
    }

    private HdfsOperationException wrapIOException(String message, IOException exception) {
        return new HdfsOperationException(message, exception);
    }
}