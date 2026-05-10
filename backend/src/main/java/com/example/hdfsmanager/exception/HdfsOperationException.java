package com.example.hdfsmanager.exception;

public class HdfsOperationException extends RuntimeException {

    private final ErrorCode errorCode;

    public HdfsOperationException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = ErrorCode.HDFS_UNAVAILABLE;
    }

    public HdfsOperationException(String message) {
        super(message);
        this.errorCode = ErrorCode.HDFS_UNAVAILABLE;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
