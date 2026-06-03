package com.hdfsmanager.metadata;

import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.util.Bytes;

public final class HBaseSchema {

    public static final byte[] CF_INFO = Bytes.toBytes("info");
    public static final byte[] CF_STAT = Bytes.toBytes("stat");
    public static final byte[] CF_BLOCK = Bytes.toBytes("block");

    public static final String FILE_METADATA = "file_metadata";
    public static final String DIRECTORY_ANALYSIS_RESULT = "directory_analysis_result";
    public static final String LOG_LEVEL_STAT = "log_level_stat";

    private HBaseSchema() {
    }

    public static TableName fileMetadataTable(String namespace) {
        return TableName.valueOf(namespace, FILE_METADATA);
    }

    public static TableName directoryAnalysisTable(String namespace) {
        return TableName.valueOf(namespace, DIRECTORY_ANALYSIS_RESULT);
    }

    public static TableName logLevelStatTable(String namespace) {
        return TableName.valueOf(namespace, LOG_LEVEL_STAT);
    }
}
