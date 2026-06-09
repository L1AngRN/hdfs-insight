package com.hdfsmanager.metadata;

import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.util.Bytes;

public final class HBaseSchema {

    public static final byte[] CF_INFO = Bytes.toBytes("info");
    public static final byte[] CF_STAT = Bytes.toBytes("stat");
    public static final byte[] CF_SINGLE = Bytes.toBytes("single");
    public static final byte[] CF_SPARK = Bytes.toBytes("spark");

    public static final String LOG_LEVEL_STAT = "log_level_stat";
    public static final String BENCHMARK_RESULT = "benchmark_result";

    private HBaseSchema() {
    }

    public static TableName logLevelStatTable(String namespace) {
        return TableName.valueOf(namespace, LOG_LEVEL_STAT);
    }

    public static TableName benchmarkResultTable(String namespace) {
        return TableName.valueOf(namespace, BENCHMARK_RESULT);
    }
}
