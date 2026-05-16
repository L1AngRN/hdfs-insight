package com.hdfsmanager.file.dto;

import java.time.Instant;

public class FileOperationResult {

    private final boolean success;
    private final String operation;
    private final String sourcePath;
    private final String targetPath;
    private final String message;
    private final Instant operatedAt;

    private FileOperationResult(boolean success, String operation, String sourcePath, String targetPath, String message, Instant operatedAt) {
        this.success = success;
        this.operation = operation;
        this.sourcePath = sourcePath;
        this.targetPath = targetPath;
        this.message = message;
        this.operatedAt = operatedAt;
    }

    public static FileOperationResult success(String operation, String sourcePath, String targetPath, String message) {
        return new FileOperationResult(true, operation, sourcePath, targetPath, message, Instant.now());
    }

    public boolean isSuccess() {
        return success;
    }

    public String getOperation() {
        return operation;
    }

    public String getSourcePath() {
        return sourcePath;
    }

    public String getTargetPath() {
        return targetPath;
    }

    public String getMessage() {
        return message;
    }

    public Instant getOperatedAt() {
        return operatedAt;
    }
}