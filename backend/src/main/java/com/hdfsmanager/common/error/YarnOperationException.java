package com.hdfsmanager.common.error;

public class YarnOperationException extends RuntimeException {

    private final ErrorCode errorCode;

    public YarnOperationException(String message) {
        super(message);
        this.errorCode = ErrorCode.YARN_UNAVAILABLE;
    }

    public YarnOperationException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = ErrorCode.YARN_UNAVAILABLE;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
