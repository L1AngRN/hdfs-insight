package com.hdfsmanager.common.error;

import com.hdfsmanager.common.api.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(HdfsOperationException.class)
    public ResponseEntity<ApiResponse<Void>> handleHdfsOperationException(HdfsOperationException exception) {
        log.warn("HDFS operation failed", exception);
        ErrorCode errorCode = exception.getErrorCode();
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }

    @ExceptionHandler(YarnOperationException.class)
    public ResponseEntity<ApiResponse<Void>> handleYarnOperationException(YarnOperationException exception) {
        log.warn("YARN operation failed", exception);
        ErrorCode errorCode = exception.getErrorCode();
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }

    @ExceptionHandler(HBaseOperationException.class)
    public ResponseEntity<ApiResponse<Void>> handleHBaseOperationException(HBaseOperationException exception) {
        log.warn("HBase operation failed", exception);
        ErrorCode errorCode = exception.getErrorCode();
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.fail(errorCode, exception.getMessage()));
    }


    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException exception) {
        log.warn("Upload file size exceeded", exception);
        ErrorCode errorCode = ErrorCode.INTERNAL_ERROR;
        return ResponseEntity
                .badRequest()
                .body(ApiResponse.fail(errorCode, "上传文件过大，当前最大支持 2GB"));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception exception) {
        log.error("Unhandled API exception", exception);
        ErrorCode errorCode = ErrorCode.INTERNAL_ERROR;
        return ResponseEntity
                .status(errorCode.getHttpStatus())
                .body(ApiResponse.fail(errorCode, errorCode.getMessage()));
    }
}

