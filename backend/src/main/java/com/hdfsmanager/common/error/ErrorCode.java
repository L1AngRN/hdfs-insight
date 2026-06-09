package com.hdfsmanager.common.error;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    SUCCESS("SUCCESS", "OK", HttpStatus.OK),
    HDFS_UNAVAILABLE("HDFS_UNAVAILABLE", "HDFS service is unavailable", HttpStatus.SERVICE_UNAVAILABLE),
    YARN_UNAVAILABLE("YARN_UNAVAILABLE", "YARN service is unavailable", HttpStatus.SERVICE_UNAVAILABLE),
    HBASE_UNAVAILABLE("HBASE_UNAVAILABLE", "HBase service is unavailable", HttpStatus.SERVICE_UNAVAILABLE),
    SPARK_JOB_FAILED("SPARK_JOB_FAILED", "Spark job submission failed", HttpStatus.INTERNAL_SERVER_ERROR),
    INTERNAL_ERROR("INTERNAL_ERROR", "Internal server error", HttpStatus.INTERNAL_SERVER_ERROR);

    private final String code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(String code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
