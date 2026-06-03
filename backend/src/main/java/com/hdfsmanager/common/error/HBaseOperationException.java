package com.hdfsmanager.common.error;

public class HBaseOperationException extends RuntimeException {

    private final ErrorCode errorCode;

    public HBaseOperationException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = ErrorCode.HBASE_UNAVAILABLE;
    }

    public HBaseOperationException(String message) {
        super(message);
        this.errorCode = ErrorCode.HBASE_UNAVAILABLE;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
